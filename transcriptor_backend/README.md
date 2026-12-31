# Transcriptor · backend

API de la plataforma de actas de vista de la causa. Recibe el video de Meet, extrae el audio en el servidor, lo pone en cola para el PC con GPU, guarda la transcripción que este devuelve y arma el acta en Word y PDF a partir de una plantilla que edita Relatoría.

Spring Boot 4.1 · Java 21 · MySQL 8 · esquema generado por Hibernate (`ddl-auto`).

## Requisitos

- JDK 21 (`JAVA_HOME` apuntando a él; el JDK 17 no compila el proyecto)
- MySQL 8.0.1 o superior (la cola usa `FOR UPDATE SKIP LOCKED`)
- FFmpeg y ffprobe en el PATH, o sus rutas en `FFMPEG` y `FFPROBE`
- LibreOffice, solo para el PDF del acta (`soffice` en el PATH o su ruta en `LIBREOFFICE`). Sin él, el Word funciona igual y el PDF responde 503 con el motivo

Cómo instalar los dos: [FFmpeg y LibreOffice](#ffmpeg-y-libreoffice).

## FFmpeg y LibreOffice

Se instalan en el equipo donde corre el backend:
- **FFmpeg** extrae el audio del video cuando se sube.
- **LibreOffice** convierte el Word del acta a PDF.

El worker del PC con GPU no los necesita, porque el pipeline trae su propio FFmpeg dentro de la imagen Docker. Si el backend también corre en ese PC, se instalan ahí.

### Windows

```powershell
winget install --id Gyan.FFmpeg.Essentials -e
winget install --id TheDocumentFoundation.LibreOffice -e   # pide permisos de administrador
```

- winget agrega FFmpeg al PATH del usuario. Para que lo encuentre, cierra y vuelve a abrir la terminal; si usas la terminal de VS Code, reinicia VS Code.
- LibreOffice no entra al PATH. Pon su ruta en `.env`:

  ```
  LIBREOFFICE=C:/Program Files/LibreOffice/program/soffice.exe
  ```

### Ubuntu 24.04 (servidor o WSL2)

```bash
sudo apt update
sudo apt install -y ffmpeg libreoffice-writer-nogui fonts-liberation
```

- `libreoffice-writer-nogui` instala solo el procesador de textos, sin interfaz gráfica, y alcanza para convertir a PDF.
- `fonts-liberation` es necesario porque la plantilla usa Arial y Linux no la trae. Liberation Sans ocupa lo mismo que Arial, así que el PDF sale con los mismos saltos de línea y de página que el Word.

Con eso, `ffmpeg`, `ffprobe` y `soffice` quedan en el PATH y el `.env` no necesita rutas.

### Comprobar

```bash
ffmpeg -version | head -1
ffprobe -version | head -1
soffice --version        # Ubuntu
```

En Windows, desde PowerShell:

```powershell
ffmpeg -version | Select-Object -First 1
& "C:\Program Files\LibreOffice\program\soffice.com" --version
```

Para probar que el backend los encuentra, primero arráncalo. Luego, en el portal:
- **FFmpeg:** sube un video en la ficha de la audiencia. Si falta, la subida responde con el motivo.
- **LibreOffice:** pulsa «Descargar PDF» en el acta. Si falta, responde 503 y dice que no lo encontró.

El primer PDF después de arrancar el backend tarda de 20 a 30 segundos, porque LibreOffice crea su perfil en `TRABAJO_DIR/libreoffice`. Los siguientes tardan unos 3 segundos. El límite es de 2 minutos (`app.acta.tiempo-maximo-pdf`).

## Levantar en desarrollo

1. Crear la base y el usuario (una vez):

   ```sql
   CREATE DATABASE transcriptor CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
   CREATE USER 'transcriptor'@'localhost' IDENTIFIED BY 'cambiar';
   GRANT ALL PRIVILEGES ON transcriptor.* TO 'transcriptor'@'localhost';
   ```

2. Copiar `.env.example` como `.env` y completar `DB_CLAVE`.

3. Arrancar. Hibernate crea las tablas y la aplicación crea la sala por defecto:

   ```sh
   ./mvnw spring-boot:run
   ```

4. Abrir el contrato de la API en <http://localhost:8080/swagger-ui.html>.

## Producción en un solo PC

En el piloto, el portal, MySQL y el worker corren en el PC Ryzen: los pasos están en [DESPLIEGUE_PC_RYZEN.md](../DESPLIEGUE_PC_RYZEN.md), y `deploy/instalar-portal.sh` compila e instala el servicio. Dos valores del `.env` cambian respecto al desarrollo:
- `FRONT_DIR`: carpeta del portal compilado (`ng build`). El backend lo sirve en el mismo puerto que la API, sin `ng serve` ni CORS. Las rutas de Angular (`/bandeja`, `/audiencias/7/revision`) reciben `index.html`; un archivo que no existe da 404.
- `WORKER_SOLO_LOCAL=true` (por defecto): `/api/worker/**` solo responde a llamadas del mismo equipo, y otro PC de la red recibe 403. Va en `false` solo si el worker está en otro PC y llega por WireGuard.

## Estructura

```
config/       propiedades, CORS, almacén (local o SFTP), datos iniciales
controller/   Audiencia, Grabacion, Revision, AnalisisIa, Acta, Plantilla, Worker y Catalogo
dto/          request/, response/, acta/ (documento del acta) y worker/ (contrato con el PC con GPU)
entity/       entidades JPA, enums/ y converter/ (columnas JSON)
repository/   Spring Data JPA
service/      interfaces, impl/ y reglas/ (roles, actos, fórmulas, verificación, alertas y armado del acta)
mapper/       MapStruct (entidad → DTO); RevisionMapper a mano porque usa las reglas
integration/  FFmpeg, almacén de archivos, Word (docx4j) y PDF (LibreOffice)
scheduler/    conversión de videos, vencimiento de trabajos, limpieza de caché
exception/    errores en formato Problem Details
util/         usuario, huellas, reparto de palabras, rango de hablantes, texto, rol efectivo, etiquetas, fecha y hora en letras
```

## Estados de la audiencia

`PROGRAMADA` → (sube video) `PREPARANDO_AUDIO` → `EN_COLA` → (el PC reclama) `TRANSCRIBIENDO` → `POR_IDENTIFICAR` → `POR_REVISAR` → `VALIDADA`. Una falla definitiva de la transcripción lleva a `ERROR`.

- **Al llegar la transcripción** se crean voces e intervenciones y se propone un rol por voz según lo que dice (sin huellas de voz). Queda `POR_IDENTIFICAR`.
- **Al confirmar la última voz** se clasifican los actos por reglas y la audiencia pasa a `POR_REVISAR`. No hace falta el LLM: las reglas dejan una base.
- **Análisis con IA** (opcional, a pedido o automático con `IA_ANALISIS_AUTOMATICO=true`): mientras el PC lo procesa la audiencia está `ANALIZANDO` y vuelve a `POR_REVISAR`. Si falla, queda la clasificación por reglas.
- **Lo que Relatoría hace a mano manda.** Si cambia el acto, la sección, la parte o el subtipo, la intervención queda con `clasificacionManual` y ni las reglas ni la IA la tocan. Si escribe el texto, queda `MANUAL` y la IA no lo reemplaza.
- **Las fórmulas las arma el servidor**, nunca el LLM. El LLM solo redacta resúmenes e informes; las resoluciones las pega Relatoría.
- **Validar** exige `POR_REVISAR`, ningún trabajo de IA en curso y ningún control abierto (los `REVISAR` deben estar marcados). Además:
  1. Guarda cada fórmula como texto, para que el acta no cambie aunque luego cambien las reglas o se borre el literal.
  2. Guarda la versión validada y su Word en el almacén (`actas/<año>/audiencia-<id>/acta-v<n>.docx`) con su SHA-256: cada descarga entrega ese mismo archivo.
  3. Borra la transcripción literal, las palabras, las citas y las intervenciones que no van al acta (RA 000022-2025-CE-PJ; `app.acta.borrar-literal=true`). El audio se conserva.
- **Reabrir** vuelve a `POR_REVISAR` con el motivo en la auditoría. La versión validada queda en el historial. Si se borró el literal, solo se corrige el texto del acta: no se puede reclasificar, dividir ni pedir la IA.

## API del portal

| Método | Ruta | Uso |
| --- | --- | --- |
| GET | `/api/catalogos` | Estados, actos, secciones y roles con sus textos |
| GET | `/api/audiencias?estado=&texto=&desde=&hasta=&page=&size=` | Bandeja |
| GET | `/api/audiencias/cifras` | Conteo por estado |
| POST | `/api/audiencias` | Nueva audiencia con los datos del distribuidor |
| POST | `/api/agenda/importar-pdf` | Crea o completa las audiencias del día desde los PDF de la intranet (`archivos`, multipart, hasta 20). `simular=true` solo muestra lo que haría |
| GET / PUT | `/api/audiencias/{id}` | Ficha y corrección de datos del distribuidor |
| PUT | `/api/audiencias/{id}/datos-vista` | Tipo de resolución, apelante, director de debates, asistencia |
| POST | `/api/audiencias/{id}/grabaciones` | Subir video (`archivo`, multipart). Responde 202 |
| GET | `/api/grabaciones/{uuid}` | Estado de la conversión |
| GET | `/api/grabaciones/{uuid}/audio` | Audio para el reproductor (admite `Range`) |
| GET | `/api/audiencias/{id}/transcripcion` | Revisión completa: voces, intervenciones (con palabras y tiempos), fórmula y texto final de cada una, último trabajo |
| PUT | `/api/audiencias/{id}/voces/{vozId}` | `{"rol":"JUEZ","indiceJuez":1,"confirmada":true}`. Al confirmar la última, clasifica |
| POST | `/api/audiencias/{id}/clasificacion` | Vuelve a clasificar por reglas lo no manual (reemplaza lo que propuso la IA). Útil tras cambiar un rol |
| POST | `/api/intervenciones/{id}/union` | Une la intervención con la anterior. Conserva lo escrito a mano y descarta lo redactado por la IA. 409 con un trabajo de IA en curso |
| PUT | `/api/intervenciones/{id}` | Estado completo de la fila: acto, sección, parte, subtipo, turno, texto, confirmada, corrección del hablante. `version` para no pisar a otro (409) |
| POST | `/api/intervenciones/{id}/division` | `{"indicePalabra":12}`. Corta antes de esa palabra; devuelve las dos partes |
| POST | `/api/audiencias/{id}/correccion` | Vuelve a corregir la transcripción con los nombres de la audiencia y el glosario actual. Responde cuántos cambios hizo |
| DELETE | `/api/intervenciones/{id}/correcciones/{grupo}` | Deshace una corrección: vuelve lo que transcribió el modelo, y el corrector ya no lo toca |
| GET / POST | `/api/glosario` | Términos del glosario. `{"correcto":"demandada","variantes":["de mandada"],"activo":true}` |
| PUT / DELETE | `/api/glosario/{id}` | Editar (con `version`, 409 si otro lo cambió) o borrar un término |
| GET | `/api/audiencias/{id}/alertas` | Control del acta. `BLOQUEA` impide validar; `REVISAR` se puede marcar |
| PUT / DELETE | `/api/audiencias/{id}/alertas/{clave}/revisada` | Marca o desmarca una alerta de nivel `REVISAR` |
| PUT | `/api/audiencias/{id}/datos-manuales` | Hora de inicio, hora de cierre y nota al pie |
| POST | `/api/audiencias/{id}/analisis-ia` | Encola clasificación y redacción con el LLM. 202 |
| POST | `/api/audiencias/{id}/redaccion-ia` | `{"intervencionesIds":[...]}` o vacío para todos los resúmenes e informes pendientes. 202 |
| GET | `/api/audiencias/{id}/acta` | Acta armada (el borrador al día o la versión validada), con el origen de cada dato y las versiones |
| POST | `/api/audiencias/{id}/acta/versiones` | Guarda el borrador actual. `{"comentario":"..."}` opcional. 201 |
| POST | `/api/audiencias/{id}/acta/validacion` | `{"contrastada":true,"comentario":"..."}`. 409 con el motivo si falta algo |
| POST | `/api/audiencias/{id}/acta/reapertura` | `{"motivo":"..."}`. Vuelve a borrador |
| GET | `/api/audiencias/{id}/acta/documento?formato=docx\|pdf` | Acta vigente. Un borrador lleva la marca «BORRADOR…» |
| GET | `/api/audiencias/{id}/acta/versiones/{n}/documento?formato=docx\|pdf` | Una versión guardada |
| GET | `/api/plantillas` · `/api/plantillas/marcadores` | Plantilla activa de cada sala y marcadores que entiende |
| GET | `/api/plantillas/{salaId}/archivo` | Descarga la plantilla Word activa |
| POST | `/api/plantillas/{salaId}` | Sube una nueva (`archivo`, multipart, .docx con `${CUERPO}`) |
| POST | `/api/plantillas/{salaId}/restauracion` | Vuelve a la plantilla de fábrica, como una versión más |

Sin Spring Security todavía: el portal envía el encabezado `X-Usuario` para la auditoría.

### Plantilla del acta

La plantilla es un `.docx` por sala que Relatoría edita en Word: membrete, logo, márgenes, fuente y pie de página. El servidor solo reemplaza los marcadores y pone el cuerpo del acta (título, datos, apertura, secciones y cierre) donde está `${CUERPO}`, que debe ir solo en su párrafo.

| Marcador | Se reemplaza por |
| --- | --- |
| `${CUERPO}` | El acta completa |
| `${EXPEDIENTE}` | Número de expediente |
| `${SALA}` · `${SEDE}` · `${CORTE}` | Nombre de la sala, ciudad y corte (`ACTA_CORTE`) |
| `${PROCEDENCIA}` | Juzgado de origen, para el «PROCEDE:» del membrete |
| `${FECHA}` | Fecha de la audiencia en letras |
| `${MARCA_BORRADOR}` | Aviso de borrador; vacío en el acta validada (el párrafo se quita) |

Si Word parte un marcador en varios trozos al editarlo, igual se reemplaza. Si la plantilla no tiene `${MARCA_BORRADOR}`, el aviso va al inicio del cuerpo: un borrador nunca sale sin marca. La primera vez se crea la plantilla de fábrica (A4, Arial 11).

El cuerpo sigue el formato de las actas de la Sala: bloque de datos sin tabla, párrafos con relleno de guiones, nota al pie real después de «Jueces Superiores», seis secciones con título y cada intervención como `mm:ss **Quién:** texto.-----`. Las redacciones de argumentos e informes terminan en «; más detalles registrados en el audio.», que pone el servidor.

**Si la base ya tenía una plantilla guardada**, sigue usando la anterior, con el membrete viejo. Para tomar el membrete nuevo (corte a la izquierda; sala, `EXP:` y `PROCEDE:` a la derecha) entra a Plantilla y pulsa «Restaurar plantilla de fábrica».

| Variable | Por defecto | Para qué |
| --- | --- | --- |
| `ACTA_RELATOR_FEMENINO` | `false` | «la relatora» en lugar de «el relator» en el texto fijo |
| `ACTA_SECRETARIO_FEMENINO` | `true` | «la secretaria de Sala»; `false` para «el secretario» |

### Corrección de la transcripción y glosario

El modelo de transcripción se equivoca en palabras que el sistema ya conoce. Cuando llega cada transcripción, antes de sugerir roles y clasificar, el servidor corrige:

| Qué | Ejemplo | De dónde lo sabe |
| --- | --- | --- |
| Nombres que se parecen al oído | «Cochira Morihuanca» → «Coaquira Mollehuanca» | Colegiado, relator, secretario, partes y abogados de la audiencia |
| Número de expediente | «JR-LEAL-01» → «JR-LA-01» | El expediente de la audiencia (mismo número y año) |
| «Puno» escrito como «1» | «Resolución 14. 1.6 de mayo» → «Puno, 6 de mayo»; «Distrito Judicial de 1» | La sede de la sala |
| Variantes del glosario | «de Mandada» → «demandada» | Glosario |
| Términos del glosario sin variantes | «colegatura» → «colegiatura» | Glosario (por parecido) |

Es conservador a propósito:
- Un nombre se cambia solo si empieza con mayúscula y suena casi igual. La comparación es fonética del castellano: b/v, s/z/c, ll/y, qu/k, hua/gua, h muda.
- Las palabras comunes de audiencia no se cambian nunca.
- Tampoco se cambian el plural ni el género de un término («colegiaturas», «demandado»), ni las mayúsculas de un nombre ya bien escrito.
- Si dos nombres se parecen por igual, no se cambia ninguno.

Cada palabra corregida guarda lo que se transcribió (`palabras[].correccion`, con el motivo y lo de antes). En Revisión aparece subrayada con la lista de cambios, y cada uno se puede deshacer. Lo deshecho queda protegido (`sinCorregir`) y no se vuelve a corregir.

La redacción de la IA y sus citas pasan por las mismas correcciones, porque la IA copia los errores del literal. Los nombres no salen del servidor: la IA sigue recibiendo solo roles.

**Glosario.** Relatoría lo mantiene en la página Glosario, o desde Revisión: selecciona lo mal transcrito y pulsa «Agregar al glosario». Cada término tiene la forma correcta y, si se quiere, las variantes con que la transcripción lo escribe:
- **Con variantes**, se reemplaza la variante exacta, sin importar tildes ni mayúsculas.
- **Sin variantes**, el término se busca por parecido, y solo si tiene 8 letras o más.

Una variante de menos de 3 letras se rechaza, porque cambiaría palabras que están bien.

La primera vez se crean 8 términos de ejemplo («de mandada», «aposonamiento», «colegatura»…). Si Relatoría borra términos, no se vuelven a crear.

Un término nuevo se aplica a las próximas transcripciones. En una audiencia ya transcrita hay que pulsar «Volver a corregir» en Revisión (`POST /api/audiencias/{id}/correccion`). Al validar, el literal y sus marcas se borran como siempre.

**Refuerzo en el modelo de transcripción.** Además de corregir después, el servidor manda al worker, con cada transcripción, las frases que el modelo debe preferir (`frases` en la respuesta de `/reclamar`):
- los nombres de la audiencia, en la forma del acta y en el orden en que se dicen («Néstor Huaraya Colquehuanca»), sus tramos de dos palabras y los apellidos y nombres sueltos;
- los tramos de hasta tres palabras de las organizaciones;
- la sede y los términos del glosario (nunca sus variantes, que son lo mal transcrito).

Son 300 frases como máximo. Canary las refuerza en modo rápido: tarda lo mismo que sin refuerzo, y el corrector arregla después lo que se escape. El modelo de la audiencia queda como «nvidia/canary-1b-v2 · refuerzo de N frases». Los nombres solo van al PC con GPU, que de todos modos los escucha en el audio; el LLM sigue sin recibirlos.

### Importar la agenda desde los PDF de la intranet

Relatoría sube en «Importar agenda» de la Bandeja uno o varios de los PDF que ya genera la intranet (fase 1). El portal primero simula y muestra qué haría con cada causa; nada se guarda hasta pulsar «Importar».

| PDF | Qué aporta |
| --- | --- |
| Programación de vistas de la causa (25 columnas) | Expediente, hora, materia, proceso, procedencia, resolución apelada, colegiado de la causa, relator, secretario, partes con DNI o RUC y domicilio, abogados con colegiatura y casillas |
| Agenda | Orden, abogados con su cargo (abogado, procurador, apoderado), quién apela |
| Cuadro de vistas de la causa | Hora, informe oral (S/N), colegiado del día |
| Relación de expedientes con audiencias | Conformación de la Sala, relator, día de audiencia |

Basta uno cualquiera para crear las audiencias; con la programación y la agenda juntas se llenan casi todos los datos. Si falta alguno de esos dos, el resultado lo avisa.

Reglas:

- Una causa se identifica por expediente y fecha. Importar dos veces el mismo PDF no duplica nada: la segunda vez sale «Sin cambios».
- Cuando dos PDF traen el mismo dato, manda la programación, luego la agenda, el cuadro y la relación.
- En una audiencia que ya existe, solo se llenan los datos vacíos. Si la intranet dice otra cosa que lo ya escrito, se mantiene lo escrito y queda un aviso en la audiencia («Intranet: …»). Una audiencia con acta validada no se toca.
- Los nombres se pasan a mayúsculas y minúsculas con tildes y en orden natural cuando la intranet los trae en mayúsculas («CASTILLO SOLORZANO RAUL ANIBAL» → «Raúl Aníbal Castillo Solórzano»). Si el PDF pega dos palabras, se reconocen igual.
- La sala se reconoce por su nombre dentro del título del PDF.

**Abogados que asistieron.** La intranet trae todos los abogados de cada parte, pero en la audiencia suele acreditarse uno. Cada abogado tiene el campo «Asistió» en la ficha. Si nadie lo marcó, el acta toma al abogado que se nombra en la acreditación (dos palabras de su nombre, su colegiatura o su casilla). Si no se puede deducir y hay más de dos, el control del acta pregunta cuál asistió. Al validar, se guarda «Asistió: sí» en los que salieron en el acta.

## API del worker

El PC con GPU se identifica con `X-Worker`. Mientras no haya seguridad, `/api/worker/**` solo atiende llamadas del mismo equipo (`WORKER_SOLO_LOCAL`); si el worker está en otro PC, solo debe ser alcanzable por el túnel WireGuard.

El worker que consume esta API está en `transcriptor_prototipo/worker/` (Python, servicio de systemd en el PC). Su README explica la instalación, los reintentos y cómo trabaja el LLM.

| Método | Ruta | Detalle |
| --- | --- | --- |
| POST | `/api/worker/trabajos/reclamar` | 200 con el trabajo y su plazo, o 204 si no hay nada en cola |
| GET | `/api/worker/trabajos/{id}/audio` | Audio con su huella en `X-Checksum-SHA256` |
| PUT | `/api/worker/trabajos/{id}/latido` | `{"paso":"ASR","avance":40}`. Renueva el plazo. 409: el trabajo ya no es suyo, abandonarlo |
| PUT | `/api/worker/trabajos/{id}/resultados/transcripcion` | `transcript.json` de `merge.py`, tal cual. Repetirlo no duplica |
| GET | `/api/worker/trabajos/{id}/contexto` | Trabajos `ANALISIS_IA` y `REDACCION`: intervenciones con el hablante por rol (sin nombres), el acto actual y los catálogos |
| PUT | `/api/worker/trabajos/{id}/resultados/analisis` | `{"modelo","versionPrompt","clasificaciones":[...],"redacciones":[{"intervencionId","texto","citas"}]}`. Repetirlo no duplica |
| POST | `/api/worker/trabajos/{id}/falla` | `{"paso":"ASR","mensaje":"...","reintentable":true}` |

El campo `tipo` del trabajo reclamado dice qué hacer: `TRANSCRIPCION` (descargar audio y correr el pipeline), `ANALISIS_IA` (clasificar y redactar) o `REDACCION` (solo redactar las intervenciones con `redactar: true`). Un solo worker atiende la cola en orden; el PC carga un modelo a la vez.

El servidor verifica las `citas` del LLM contra el literal y las cifras y nombres de cada redacción contra lo dicho y el expediente. Lo que no encuentra aparece como alerta.

Sin latido durante `WORKER_PLAZO` (10 min), el trabajo vuelve a la cola. Tras 3 intentos queda `FALLIDO`.

### Probar el contrato sin el PC

Con una audiencia creada y su video ya convertido (estado `EN_COLA`):

```sh
curl -s -X POST -H "X-Worker: prueba" localhost:8080/api/worker/trabajos/reclamar
curl -s -H "X-Worker: prueba" -o audio.flac -D - localhost:8080/api/worker/trabajos/1/audio
curl -s -X PUT -H "X-Worker: prueba" -H "Content-Type: application/json" \
     -d '{"paso":"ASR","avance":50}' localhost:8080/api/worker/trabajos/1/latido
curl -s -X PUT -H "X-Worker: prueba" -H "Content-Type: application/json" \
     --data-binary @transcript.json localhost:8080/api/worker/trabajos/1/resultados/transcripcion
```

`transcript.json` puede ser cualquier salida de `transcriptor_prototipo/data/output/<id>/<modelo>/`.
