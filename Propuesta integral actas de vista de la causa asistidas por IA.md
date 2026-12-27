# Propuesta integral: actas de vista de la causa asistidas por IA

## Recomendación

El backend en Spring Boot, la base de datos y el portal van en el servidor virtual de la institución. El PC Ryzen queda solo como motor de IA: no guarda expedientes y no abre ningún puerto. La plataforma es una aplicación independiente que se abre desde la intranet, no un módulo programado dentro de ella.

Hay dos condiciones que resolver antes de procesar audiencias reales:

## Qué cambió respecto del prototipo

El prototipo SIRA resuelve juicios orales penales. Los requisitos actuales piden actas de vista de la causa de la Sala Laboral, con otra estructura y otra fuente de datos.

| Tema | Prototipo SIRA | Requisito actual |
| --- | --- | --- |
| Órgano y acto | Juzgados y sala penales, juicio oral | Sala Superior Laboral, vista de la causa en segunda instancia |
| Idioma | Castellano y derivación de segmentos en aimara | Solo castellano |
| Grabación | Sala de audiencias | Video de Google Meet |
| Estructura | 7 hitos del juicio oral | Acreditación, incidencias, resolución apelada, emisión y notificación |
| Texto del acta | Lista de hitos | Diálogo refinado en tercera persona, con hora y emisor |
| Datos del expediente | Campos del SIJ | Agenda de la intranet en JSON, por sala y fecha |
| Plantilla | Formulario fijo | «Contorno» con datos fijos, automáticos y manuales |

El documento de requisitos tiene tres puntos que deben corregirse antes de programar:

- **Numeración del distribuidor.** El acta de muestra usa \[11\] para «Actuación» y \[10\] para la secretaria. En la tabla, 10 es el relator, 11 es el secretario y no existe una columna «Actuación»; la más cercana es 8, resolución apelada. Además, el numeral 3.3.2 c invierte mes \[1\] y día \[2\]. Conviene usar claves con nombre, como `expediente.numero`, en vez de números.
- **Ejemplo del anexo 2.** Declara ausente a la parte demandante y luego transcribe intervenciones de su abogado. También llama «apelante (demandante)» a quien defiende a la demandada. No sirve como referencia de calidad sin corregirlo.
- **Formato .txt.** La muestra lleva logotipo, tablas y nota al pie, que un .txt no admite. Se propone plantilla Word y salida en Word y PDF.

## Arquitectura

El servidor virtual alcanza para todo lo que no usa GPU; el PC se reserva para los modelos. Un corte de luz o de internet en el hogar solo demora la cola: el portal, los expedientes y las actas siguen disponibles.

*Diagram: El PC de IA pide trabajo al servidor; nadie entra al PC (Arquitectura del piloto: servidor institucional y PC de IA)*

+ Red institucional
  + Intranet · Enlace de acceso · Usuario institucional
  + Agenda de la intranet · Programación de audiencias · JSON por sala y fecha
  + Servidor virtual, 17 GB de RAM
    + Portal web · Carga, revisión con audio y validación del acta
    + Backend Spring Boot · Usuarios, cola, plantilla, auditoría, extracción de audio
    + MySQL · Expedientes y actas
    + Almacén SFTP · Audio y versiones
+ Conexión saliente por VPN o HTTPS
+ Reclama trabajo, baja audio, sube JSON
+ Red de hogar (piloto) · Sin puertos abiertos · Sin base de datos · Audio borrado al terminar
  + PC Ryzen: worker en Python con GPU (highlighted) · 1. Transcripción (Canary) · 2. Hablantes (pyannote) y unión · 3. Secciones y refinado (LLM local) · Un modelo en memoria a la vez
+ Intranet → Servidor virtual, 17 GB de RAM
+ Agenda de la intranet → Servidor virtual, 17 GB de RAM
+ PC Ryzen: worker en Python con GPU → Servidor virtual, 17 GB de RAM

| Criterio | Todo en el PC de hogar | Backend en la institución, IA en el PC | Todo en la red institucional |
| --- | --- | --- | --- |
| Continuidad del portal | Depende de la luz y del internet del hogar | Del servidor virtual | Del servidor virtual |
| Datos fuera de la institución | Todos, de forma permanente | Solo el audio en proceso | Ninguno |
| RAM para los modelos | Compartida con Java y la base de datos | Los 32 GB | Los 32 GB |
| Acceso de usuarios | Exige publicar el PC en internet | Red interna | Red interna |
| Uso recomendado | Solo desarrollo | **Piloto** | **Producción** |

Pasar de piloto a producción consiste en trasladar el PC y cambiar la dirección del backend en su configuración. El código no cambia.

### Cómo se conectan los dos equipos

El worker siempre inicia la conexión: pregunta si hay trabajo, descarga el audio y devuelve el resultado. Así no hace falta IP fija ni abrir el router. Informática debe habilitar una de estas rutas, en este orden de preferencia:

El túnel une solo los dos equipos. Los usuarios entran al portal por la red interna y no lo usan. La elección depende de lo que Informática pueda abrir:

| Opción | Qué debe habilitar Informática | Evaluación |
| --- | --- | --- |
| **WireGuard directo** | Un puerto UDP hacia el servidor virtual | Recomendada. Cifrado entre los dos equipos, sin terceros |
| Tailscale | Solo salida a internet por el puerto 443 | Alternativa si no se abre ningún puerto. El contenido va [cifrado de extremo a extremo](https://tailscale.com/security), pero un tercero coordina la conexión |
| HTTPS con certificado de cliente | Publicar `/api/worker` en internet | Válida, con más superficie expuesta |
| Cloudflare Tunnel | Solo salida a internet | No recomendada: [Cloudflare descifra el tráfico en sus servidores](https://www.ssdnodes.com/learn/is-cloudflare-tunnel-secure) |
| PC en la red institucional | Un punto de red | La definitiva. No necesita túnel |

Una VPN institucional para personas suele pedir inicio de sesión o un segundo factor, y eso no sirve para un worker que trabaja solo las 24 horas.

### Configuración con WireGuard

Cada equipo genera su par de claves y solo entrega la pública. En el servidor virtual:

```ini
[Interface]
Address = 10.50.0.1/24
ListenPort = 51820
PrivateKey = <clave privada del servidor>

[Peer]
PublicKey = <clave pública del PC>
AllowedIPs = 10.50.0.2/32
```

En el PC Ryzen:

```ini
[Interface]
Address = 10.50.0.2/32
PrivateKey = <clave privada del PC>

[Peer]
PublicKey = <clave pública del servidor>
Endpoint = <IP pública de la institución>:51820
AllowedIPs = 10.50.0.1/32
PersistentKeepalive = 25
```

`AllowedIPs` limita al PC a hablar solo con el servidor virtual, no con el resto de la red. `PersistentKeepalive` mantiene viva la conexión detrás del router del hogar. Si el servidor usa Linux con ufw, estas reglas dejan pasar únicamente el puerto del backend:

```sh
ufw allow in on wg0 from 10.50.0.2 to any port 8443 proto tcp
ufw deny in on wg0
```

Para impedir que el PC alcance otros equipos a través del servidor, se agrega `ufw route deny in on wg0`.

El worker llama a `https://10.50.0.1:8443/api/worker` y se identifica además con su propio certificado. Para cortar el acceso basta quitar el bloque `[Peer]` del servidor.

El servidor extrae el audio del video antes de ponerlo en cola. El PC nunca recibe imágenes de las partes y la transferencia baja a unos 115 MB por hora de audiencia en WAV de 16 kHz mono.

## Plataforma independiente con acceso desde la intranet

Conviene una aplicación propia, con su código, su base de datos y su despliegue. Para el usuario se ve como un módulo más: entra desde el menú de la intranet y, si Informática lo permite, con su misma cuenta.

- **Aislamiento de fallas.** Cargar videos y procesar en cola no debe afectar los demás servicios de la intranet.
- **Control de acceso.** Los audios y actas quedan en una base separada, con permisos y auditoría propios.
- **Réplica.** El documento de requisitos prevé extenderlo a otras salas. Una aplicación propia se amplía agregando órganos y plantillas.
- **Ritmo de cambios.** Los modelos y la plantilla cambiarán seguido durante el piloto, sin esperar las versiones de la intranet.

Programarlo dentro de la intranet solo conviene si esta ya usa Spring Boot, admite módulos desplegables por separado e Informática asume su mantenimiento.

Por dentro basta un solo backend organizado por módulos: expedientes, audiencias, trabajos, actas, plantillas y auditoría. Microservicios o n8n sumarían otro sistema que operar y proteger, sin ventaja para una cola con un solo worker.

## Flujo del acta

La IA transcribe, ordena y propone redacción. Relatoría decide, y ninguna acta sale sin su validación.

1. **Programación.** El sistema importa la agenda del módulo de programación de audiencias de la intranet y crea una audiencia por vista.
2. **Carga.** Relatoría sube el video de Meet. El servidor extrae el audio, calcula su huella digital y lo pone en cola.
3. **Transcripción literal.** Cada intervención queda con minuto, segundo y número de hablante.
4. **Identificación.** El sistema propone quién es cada hablante a partir de los convocados del expediente. Relatoría confirma escuchando un fragmento de cada voz.
5. **Secciones.** El LLM asigna cada intervención a acreditación, incidencias, resolución apelada o emisión y notificación.
6. **Refinado.** El LLM resume en tercera persona solo los argumentos y conserva la referencia a la intervención original. Lo demás se completa con fórmulas.
7. **Control automático.** Reglas fijas marcan lo dudoso antes de la revisión.
8. **Contorno.** La plantilla se completa con los datos del distribuidor y los campos manuales.
9. **Revisión y validación.** Relatoría corrige con el audio al lado, valida y descarga el acta en Word o PDF para su firma.

### Extraer solo lo que el acta necesita

El sistema no resume toda la audiencia: busca los actos que el acta exige y llena una ficha por cada uno. En el acta del anexo 2, solo 5 de las 31 intervenciones son argumentos que requieren resumen.

| Tipo de intervención | Cantidad | Cómo se genera |
| --- | --- | --- |
| Conducción del presidente o del director de debates | 16 | Fórmula fija con datos del caso |
| Respuestas breves («Ninguna», «Autoriza») | 5 | Opción detectada y confirmada |
| Informes del relator | 4 | Datos del expediente más lo dicho en audio |
| Argumentos de los abogados | 5 | Resumen del LLM en tercera persona |
| Resolución dictada en audiencia | 1 | Texto oficial insertado por Relatoría |

El proceso tiene cuatro pasos:

1. **Detectar.** Cada tramo se clasifica en una lista cerrada de actos: acreditación, informe de notificación, pedido, traslado, réplica, dúplica, pregunta de juez, respuesta, decisión y forma de notificación.
2. **Llenar la ficha.** El LLM extrae solo los campos de ese acto: quién, qué pide, con qué fundamento, qué norma cita y en qué minuto.
3. **Redactar.** La plantilla escribe las fórmulas. El LLM redacta solo los argumentos.
4. **Mostrar lo omitido.** Saludos, pruebas de sonido, repeticiones y pausas quedan fuera del acta, pero visibles en gris para que Relatoría pueda recuperarlos.

Si falta un acto obligatorio, como la forma de notificación, el sistema lo avisa en vez de inventarlo. Para encontrar estos tramos hay que transcribir la audiencia completa, pero puede conservarse solo lo que entra al acta. Eso reduce el conflicto con la prohibición de transcripción íntegra, aunque no reemplaza la consulta.

### Reglas para que el LLM no invente

- Cada frase refinada apunta a sus intervenciones de origen. Sin origen, no se muestra.
- Nombres, números, fechas, artículos y montos deben existir en la transcripción o en el distribuidor. Si no, se resaltan.
- Una parte marcada como ausente no puede tener intervenciones.
- El rol de apelante o recurrido sale del expediente, no del modelo.
- Fórmulas como «demás detalles registrados en audio» las agrega la plantilla.
- El texto de las resoluciones dictadas en audiencia **no lo genera la IA**. El sistema deja el bloque y Relatoría inserta el texto oficial.

### Depuración de ruido

El requisito pide limpiar el audio antes de transcribir. Se propone generar dos archivos desde la misma grabación:

- **Audio original**, sin filtros de ruido en formato. Es el que recibe el modelo de transcripción.
- **Copia limpia**, con menos ruido. Es la que escucha Relatoría en el portal y la que se respalda.

El filtro de ruido también borra partes suaves de la voz, como finales de palabra y consonantes débiles. Una persona lo compensa; el modelo pierde información. Un [estudio de 2025 con cuatro sistemas](https://arxiv.org/abs/2512.17562), entre ellos Whisper y Parakeet, encontró más errores al limpiar antes en todos los casos. Fue con audio médico, así que se confirma en la fase 0 transcribiendo las mismas audiencias de las dos formas. Si la copia limpia gana, se usa esa.

## Backend en Spring Boot

Spring Boot y MySQL caben con holgura en los 17 GB de RAM del servidor: se estima un uso de 5 a 7 GB en total. Falta confirmar el disco disponible. La cola vive en MySQL, sin Redis ni otro servicio.

| Componente | Elección | Motivo |
| --- | --- | --- |
| API | Spring Boot con Spring Security | Roles, sesión y certificado del worker en un solo lugar |
| Base de datos | MySQL 8; migraciones con Flyway al estabilizar el modelo | Cola segura con `FOR UPDATE SKIP LOCKED` y actas en JSON versionado |
| Audio | FFmpeg en el servidor | El video no sale de la institución |
| Documento | docx4j con plantilla Word | Relatoría edita la plantilla sin tocar código |
| Portal | Angular o React, el que ya mantenga Informática | Archivos servidos localmente, sin depender de sitios externos |

### Datos principales

| Tabla | Contenido |
| --- | --- |
| `agenda` | Sala, fecha, colegiado y secretarios del día, con el id del módulo de intranet |
| `audiencia` | Vista: orden, hora, apelante, tipo de resolución, director de debates, asistencia y estado |
| `expediente` y `parte_procesal` | Datos del expediente y cada demandante o demandado con su DNI o RUC |
| `abogado_audiencia` | Abogados, procuradores y apoderados de cada lado, con casillas |
| `grabacion` | Video recibido, audio convertido, huellas y ruta en el almacén |
| `trabajo_transcripcion` | Paso, intento, avance, plazo del worker y error |
| `voz_audiencia` | Voz detectada y a quién corresponde |
| `intervencion` | Inicio, fin, hablante, texto literal, texto del acta, acto y sección |
| `acta_version` | Contenido, autor, fecha y estado |
| `registro_auditoria` | Usuario, acción, fecha y registro afectado |

Estados de la audiencia: programada, en cola, procesando, por revisar, validada y con error.

### Integración con la agenda de la intranet

La agenda entra con el mismo JSON que publica el módulo de programación de audiencias, por sala y fecha. Mientras Informática habilita el acceso, se importa enviando ese JSON al backend; después el backend lo consulta solo. El código no cambia entre un modo y otro.

- Cada vista se identifica con `filas[].id`: importar de nuevo actualiza y no duplica.
- La importación actualiza los datos de la agenda, pero respeta lo que marca Relatoría.
- Varios demandantes en un campo, separados por « / », se guardan como partes distintas. Un lado puede tener hasta 8 abogados.
- El JSON no indica si se apela una sentencia o un auto, ni quién dirige el debate: los marca Relatoría.
- Los datos que el módulo reporta como pendientes, como la colegiatura, aparecen como avisos de la audiencia.

Para consultarlo desde el backend, el módulo debe aceptar un token de servicio, responder con `Content-Type: application/json` y, de preferencia, usar HTTPS. Hoy publica nombres y DNI por HTTP.

### Contrato con el worker

| Operación | Ruta | Detalle |
| --- | --- | --- |
| Reclamar trabajo | `POST /api/worker/trabajos/reclamar` | Entrega un trabajo con plazo de 10 minutos |
| Descargar audio | `GET /api/worker/trabajos/{id}/audio` | Incluye la huella SHA-256 para verificarlo |
| Renovar plazo | `PUT /api/worker/trabajos/{id}/latido` | Informa paso y avance |
| Entregar resultado | `PUT /api/worker/trabajos/{id}/resultados/{paso}` | Se puede repetir sin duplicar datos |
| Informar falla | `POST /api/worker/trabajos/{id}/falla` | Guarda el error y decide el reintento |

Si el PC se apaga, el plazo vence y el trabajo vuelve solo a la cola.

## Motor de IA

El pipeline de [transcriptor\_csjp](https://github.com/arkezam/transcriptor_csjp) se conserva: pasos aislados, un modelo a la vez y unión por palabra. Sus 36 pruebas de unión, evaluación y tramos pasan. Hay que corregir un defecto, agregar el LLM y cambiar la entrada por consola por un worker.

El PC tiene una NVIDIA GeForce RTX 5080 con 16 GB de memoria dedicada, 32 GB de RAM y un Ryzen 7 7800X3D. Su controlador, de julio de 2026, cumple la versión mínima que pide el repositorio (580).

### Defecto que corregir primero

Un corte de luz durante la conversión deja un WAV incompleto que la siguiente corrida da por terminado. En una prueba con un audio de 2 horas, quedó un archivo de 7 min 39 s y `run.sh` lo habría aceptado sin aviso: el acta saldría sin el resto de la audiencia.

La corrección en `merge/prep.sh` es escribir en un archivo temporal y renombrarlo al final. Se probó con el mismo corte y el paso se rehace:

```sh
tmp="$out.part.wav"
ffmpeg -nostdin -hide_banner -loglevel error -y -i "$in" -vn -ac 1 -ar 16000 -c:a pcm_s16le "$tmp"
mv "$tmp" "$out"
```

El mismo cambio corresponde a los JSON que escriben `asr.py`, `whisper_asr.py`, `diarize.py`, `turns.py` y `merge.py` (este último solo por orden, porque la unión siempre se rehace). Como segundo control, el worker debe comparar la duración del WAV con la del original.

### Ajustes

- **Entrada.** Un worker en Python, como servicio del sistema, reclama trabajos y llama a los pasos con el identificador de la audiencia. Hoy el identificador es el nombre del archivo y dos audios iguales de nombre se pisan.
- **Candado.** `run.sh` guarda un número de proceso. Tras reiniciar el PC, otro programa puede tener ese número y la cola quedaría detenida. Con un solo worker, se reemplaza por `flock`.
- **Hablantes.** El mínimo y el máximo salen de los convocados. Una vista típica tiene 3 jueces, relator y 2 abogados; las partes pueden sumar más.
- **Dudas de transcripción.** El pipeline no entrega confianza por palabra, que el prototipo sí muestra. Alternativa: transcribir también con Whisper y resaltar donde difiera de Canary. En la audiencia medida difirieron en 10 % de las palabras.
- **Diarizador.** Mantener pyannote. Los pesos de DiariZen tienen licencia no comercial (CC BY-NC 4.0) y requieren consulta legal antes de un uso institucional.

### LLM local

Se agrega un contenedor con llama.cpp que se carga después de la diarización y responde en JSON con esquema fijo. Los candidatos [caben en 16 GB con licencia Apache 2.0](https://vdf.ai/blog/best-local-llm-by-vram/):

| Modelo | Archivo | Contexto estimado |
| --- | --- | --- |
| Gemma 4 12B (Q8) | 12,7 GB | 85 mil tokens |
| Qwen3.5-9B (Q8) | 9,5 GB | 147 mil tokens |
| Ministral 3 14B (Q4) | 8,2 GB | 38 mil tokens |

El modelo se elige con una prueba a ciegas: Relatoría califica las mismas 5 audiencias redactadas por cada uno. No conviene entrenar un modelo propio en esta etapa; bastan instrucciones y ejemplos corregidos.

Si la Corte usa una edición de Google Workspace con transcripciones, la [API de Meet](https://developers.google.com/workspace/meet/api/reference/rest/v2/conferenceRecords.transcripts.entries?authuser=0) entrega qué participante habló y en qué momento. Ese dato identificaría a los hablantes mejor que la voz, y el texto seguiría saliendo de Canary. Hay que activar la transcripción en cada sesión.

## Seguridad y marco legal

El riesgo principal del piloto es tener audio judicial en una red de hogar. Se reduce limitando qué llega al PC y cuánto tiempo permanece. Esta es una lectura técnica de las normas y debe confirmarla Asesoría Legal.

### En el PC de hogar

- Solo audios con autorización escrita, y solo audio, sin nombre del expediente en el archivo.
- Disco cifrado, red separada de los demás equipos de la casa y uso exclusivo como worker.
- Borrado del audio y de los archivos intermedios cuando el servidor confirma la recepción.
- Sin acceso entrante. El certificado del worker se puede revocar desde el servidor.
- Sin huellas de voz. La ley trata como [datos sensibles a los biométricos](https://diariooficial.elperuano.pe/Normas/obtenerDocumento?idNorma=23) que identifican a una persona. La identificación se hace con los convocados y la confirmación de Relatoría.

### En el servidor institucional

- Cuenta por usuario, con roles de relator, asistente y administrador.
- Auditoría de cada carga, cambio, validación y descarga.
- Respaldo diario cifrado, con una restauración de prueba antes del piloto. El PC solo necesita el UPS; el disco de respaldo previsto debe ir con el servidor.
- Plazo de conservación por tipo de archivo, definido por la Sala. El requisito pide respaldar audio limpio, contorno, transcripción literal y acta final.

### Normas que condicionan el proyecto

| Norma | Efecto |
| --- | --- |
| [RA 000022-2025-CE-PJ](https://busquedas.elperuano.pe/dispositivo/NL/2365613-1) | Prohíbe la transcripción íntegra de audiencias grabadas. No define «íntegra» ni fija excepciones. Hasta tener respuesta, la versión literal se trata como temporal, no se incorpora al expediente y se borra al validar el acta. |
| [DS 115-2025-PCM](https://www.congreso.gob.pe/Docs/DGP/DIDP/files/ds_115-2025-pcm.pdf), reglamento de IA | Da al Poder Judicial un año desde su publicación, en septiembre de 2025, para implementar sus reglas de transparencia y de uso público de IA. El plazo ya venció. Conviene hacer la evaluación de impacto aunque este uso no figure expresamente como riesgo alto. |
| El mismo reglamento, art. 28.8 | El código de sistemas de IA pagados con fondos públicos debe publicarse con licencia abierta. El repositorio nunca debe contener audios, huellas ni claves. |
| [DS 016-2024-JUS](https://www.gob.pe/institucion/minjus/noticias/1067368-ejecutivo-aprueba-nuevo-reglamento-de-la-ley-de-proteccion-de-datos-personales), datos personales | Los incidentes de seguridad se reportan, en principio, en 48 horas. Hace falta un responsable y un procedimiento antes del piloto. |

## Pantallas

Las tres pantallas del prototipo sirven como base: bandeja, vista de trabajo y borrador de acta. Se conserva el diseño y se rehace el código, porque hoy depende de archivos externos (unpkg y Google Fonts) que una red con restricciones puede bloquear.

| Pantalla | Se conserva | Cambia |
| --- | --- | --- |
| Bandeja | Estados, filtros y avance | Órganos laborales, tipo de resolución, importación de la agenda y carga del video |
| Vista de trabajo | Audio sincronizado, índice, hablantes y búsqueda | Se retira el bloque de aimara. El índice pasa a las 4 secciones. Se agregan el texto literal y el refinado en paralelo, y las alertas |
| Borrador de acta | Datos bloqueados, texto editable y aviso de IA | Plantilla contorno, asistencia de las partes, incidencias por tipo y versiones guardadas |

Aunque el alcance sea solo castellano, conviene un botón para marcar un tramo como «no transcribible». Si alguien habla en otro idioma o el audio se corta, el modelo puede escribir texto que nadie dijo.

El visor del repositorio ya resuelve el audio sincronizado por palabra, la línea de tiempo y el cambio de nombre de hablantes. Es mejor punto de partida para la vista de trabajo que el reproductor simulado del prototipo.

## Plan por fases

Cada fase termina con una condición medible, y no se pasa a la siguiente sin cumplirla. Las metas son propuestas y se ajustan con Relatoría.

| Fase | Trabajo | Condición de salida |
| --- | --- | --- |
| 0. Habilitar y medir | Instalar Ubuntu Server 24.04, corregir el defecto del WAV, resolver la consulta legal y el túnel, transcribir 5 audiencias autorizadas con y sin filtro de ruido y corregirlas a mano | Error medido contra la versión corregida: hasta 10 % en palabras y 5 % en hablantes |
| 1. Transcripción en línea | Backend, portal, cola, worker y vista de trabajo | 10 audiencias procesadas sin usar consola. Apagar el PC a mitad de un trabajo no pierde datos |
| 2. Acta | Distribuidor, secciones, fichas por acto, refinado, controles y plantilla contorno | Relatoría valida 10 actas. Ningún nombre, número o fecha errado pasa sin alerta y no falta ningún acto obligatorio |
| 3. Piloto | Uso real en paralelo al método actual durante un mes | Tiempo por acta menor que el manual, medido antes de empezar |
| 4. Producción | PC en la red institucional, restauración de respaldo probada, manuales y extensión a otras salas | Informática acepta la operación |

La estimación previa de 1 a 2 semanas cubría solo portal, cola y worker. No incluía el backend en Spring Boot, el LLM ni la edición del acta. El calendario se fija al cerrar la fase 0, según cuántas personas desarrollen.

Por velocidad no hay riesgo: una audiencia de 38 minutos tardó 79 en el equipo sin GPU, y para una de 2 horas se estiman 6 a 12 con GPU, más el tiempo del LLM. La fase 0 debe confirmarlo.

## Decisiones pendientes

Las tres primeras bloquean el uso de audiencias reales. Las demás no impiden empezar a programar.

| Decisión | Quién | Recomendación |
| --- | --- | --- |
| Si la transcripción literal temporal es compatible con la RA 000022-2025-CE-PJ | Presidencia de la Sala, con consulta al Consejo Ejecutivo | Presentarla como insumo del acta, con borrado al validar |
| Autorización para procesar audio fuera de la institución | Presidencia de la Sala y Asesoría Legal | Limitarla al piloto, con lista de expedientes |
| Ruta de conexión del PC | Informática | Túnel WireGuard exclusivo para el PC |
| Cuándo se traslada el PC | Informática | Antes de la fase 4 |
| Token de servicio, HTTPS y campo de tipo de resolución en el endpoint de agenda | Equipo de la intranet | Mientras tanto, importar el JSON a mano |
| Tecnología de la intranet e inicio de sesión | Informática | Usar la cuenta institucional; si no es posible, cuentas propias |
| Edición de Google Workspace | Informática | Verificar si permite transcripciones de Meet |
| Disco disponible en el servidor virtual | Informática | Guardar audio, no video |
| Conservación de audios y versiones | Presidencia de la Sala | Definir un plazo por tipo de archivo |
| Si cada vista tiene su propia grabación de Meet o una sola grabación cubre la sesión | Relatoría | Una grabación por vista. Si no, hay que cortar el video antes de transcribir |

## Riesgos

| Riesgo | Respuesta |
| --- | --- |
| El acta contiene algo que nadie dijo | Referencia a la intervención original, alertas y validación obligatoria |
| Informática no autoriza la conexión desde fuera | Trasladar el PC a la red institucional y mantener el mismo diseño |
| Un modelo agota los 16 GB de la RTX 5080 | Un solo modelo cargado a la vez, partes de audio más cortas o un LLM más pequeño |
| Dos personas hablan a la vez o el audio de Meet es malo | Marcar el tramo y resolverlo escuchando |
| Solo una persona conoce el sistema | Instalación con un solo comando, manual y repositorio bajo control de la institución |
