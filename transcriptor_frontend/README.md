# Portal de Relatoría (Angular)

Pantallas para preparar la audiencia, revisar la transcripción y ver el acta. El diseño sigue el prototipo `SIRA_MVP.html`. Toda la lógica de las reglas, las fórmulas y las alertas está en el backend; el portal solo muestra y envía cambios.

## Requisitos

- Node **24.15.0** (fijado en `.nvmrc` y en `engines`). Con nvm-windows: `nvm use 24.15.0`.
- El backend (`transcriptor_backend`) en `http://localhost:8080`.

## Ejecutar

```bash
npm install
npm start          # http://localhost:4200
```

`proxy.conf.json` envía `/api` al backend, así que en desarrollo no hace falta CORS. Para producción, `npm run build` deja los archivos en `dist/transcriptor-frontend/browser/`, que se sirven detrás del mismo servidor que atiende `/api`.

Al entrar por primera vez el portal pide un nombre. Se guarda en el navegador y viaja en el encabezado `X-Usuario` para la auditoría, hasta que se agregue Spring Security.

## Pantallas

| Ruta | Pantalla | Qué hace |
|---|---|---|
| `/` | Bandeja | Cifras por estado, filtros, tabla paginada. Se actualiza cada 20 s. |
| `/audiencias/nueva` y `/audiencias/:id/expediente` | Expediente | Datos del distribuidor, datos de la vista (qué se apela, quién apela, director, asistencia) y subida del video con su progreso. |
| `/audiencias/:id/revision` | Revisión | Voces por confirmar, intervenciones con el literal y el texto del acta lado a lado, audio sincronizado palabra por palabra, alertas e IA. `?foco=<id>` lleva a una intervención. |
| `/audiencias/:id/acta` | Acta | El acta que arma el servidor (la misma del Word), con la opción de ver el origen de cada dato. Horas, nota al pie, alertas, versiones, validación, reapertura y descarga en Word o PDF. Un clic en un párrafo abre esa intervención en la revisión. |
| `/plantilla` | Plantilla | Descargar, subir o restaurar la plantilla Word del acta, con la lista de marcadores. |

En la revisión, la barra espaciadora reproduce o pausa el audio (fuera de los campos de texto). «Escucha limpia» aplica filtros de voz en el navegador; no cambia el audio guardado.

## Estructura

```
src/app/
├─ core/       modelos (= DTO del backend), api, catálogo, usuario, avisos y la audiencia abierta
├─ shared/     formato de tiempos y fechas, chip de estado, cabecera, lista de alertas, roles
└─ features/
   ├─ bandeja/
   ├─ expediente/
   ├─ revision/   página, intervención, reproductor y el estado de la pantalla (revision-store)
   ├─ acta/
   └─ plantilla/
```

Componentes *standalone* con *signals*, sin zone.js y sin librerías de componentes: los estilos del prototipo están en `src/styles.css`. Las fuentes (IBM Plex Sans y Mono, Source Serif 4) se sirven desde el propio servidor con `@fontsource`, sin pedir nada a Google Fonts.

## Corrección y glosario

En Revisión, las palabras que corrigió el servidor (nombres de la audiencia, expediente, «Puno» y glosario) aparecen subrayadas. Debajo de cada intervención está la lista de cambios, con «Deshacer». La barra tiene dos botones más:
- **«Volver a corregir»** aplica de nuevo los nombres y el glosario.
- **«Agregar al glosario»** guarda lo que esté seleccionado en «Lo que se dijo» como variante del término correcto, y vuelve a corregir.

La página **Glosario** (enlace en la cabecera) lista los términos y permite agregarlos, editarlos, desactivarlos y borrarlos.

## Importar agenda

En la Bandeja, «Importar agenda» acepta uno o varios PDF de la intranet (programación, agenda, cuadro o relación). Al elegirlos, el portal simula la importación y muestra qué haría con cada causa: crearla, completarla, dejarla igual u omitirla, con los cambios y avisos. Nada se guarda hasta pulsar «Importar». Las reglas están en el README del backend.

## Pendiente

- **Inicio de sesión**, cuando el backend tenga Spring Security.
