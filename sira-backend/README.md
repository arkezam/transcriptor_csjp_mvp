# SIRA · backend

Recibe el video de Google Meet, extrae el audio mono de 16 kHz, lo guarda por SFTP, FTP o en disco y deja la audiencia en la cola de transcripción.

## Requisitos

- Java 21 y Maven 3.9
- FFmpeg en el PATH (`ffmpeg -version`)
- MySQL 8

## Levantar en desarrollo

```sh
docker compose up -d          # MySQL y un SFTP de prueba (opcional)
cp .env.example .env          # completar
mvn spring-boot:run
```

Con el SFTP del `docker-compose.yml`: `ALMACEN_HOST=localhost`, `ALMACEN_PUERTO=2222`, `ALMACEN_USUARIO=sira`, `ALMACEN_CLAVE=cambiar`, `ALMACEN_RAIZ=audios`.

Spring lee el `.env` de la carpeta desde donde se ejecuta (`spring.config.import`). Las variables del sistema tienen prioridad.

## Probar

```sh
# 1. Crear la audiencia
curl -s localhost:8080/api/audiencias -H 'Content-Type: application/json' -d '{
  "numeroExpediente": "00000-2026-0-2101-JR-LA-01",
  "materia": "Pago de beneficios sociales",
  "proceso": "Ordinario laboral (Nueva Ley Procesal del Trabajo)",
  "procedencia": "Juzgado de Trabajo - Sede Puno",
  "resolucionApelada": "Sentencia N° 112-2025",
  "fechaProgramada": "2026-10-28T08:40:00",
  "tipoResolucionApelada": "SENTENCIA",
  "apelante": "DEMANDADO",
  "relator": "Luis Borrador Vilca",
  "secretario": "Elena Plantilla Cruz",
  "colegiado": [
    {"nombre": "Juan Prueba Salas", "cargo": "PRESIDENTE", "directorDebates": false},
    {"nombre": "María Ensayo Luna", "cargo": "PRIMER_INTEGRANTE", "directorDebates": true},
    {"nombre": "Pedro Boceto Ríos", "cargo": "SEGUNDO_INTEGRANTE", "directorDebates": false}
  ],
  "demandante": {"nombre": "Ana Ficticia Quispe", "abogado": "Carlos Modelo Huanca", "colegiatura": "CAP 0001", "casillaElectronica": "10001"},
  "demandado": {"nombre": "Transportes Demostración S.A.C.", "abogado": "Beatriz Muestra Flores", "colegiatura": "CAP 0002", "casillaElectronica": "10002"}
}'

# 2. Subir el video (responde 202 con el uuid)
curl -s -F "archivo=@grabacion-meet.mp4" localhost:8080/api/audiencias/1/grabaciones

# 3. Consultar el estado hasta ALMACENADA
curl -s localhost:8080/api/grabaciones/{uuid}

# 4. Descargar el audio y verificar la huella
curl -s -D - -o audio.flac localhost:8080/api/grabaciones/{uuid}/audio
sha256sum audio.flac            # debe coincidir con X-Checksum-SHA256
```

## Flujo

1. `POST /grabaciones` guarda el video en `TRABAJO_DIR/entrantes` y lo deja `RECIBIDA`.
2. `ProcesadorGrabaciones` toma una por vez: verifica que tenga audio, convierte, compara duraciones, sube al almacén y crea el `TrabajoTranscripcion`.
3. Si falla, reintenta hasta 3 veces. Un archivo sin audio o dañado pasa a `ERROR` sin reintentos.
4. Si el servidor se reinicia a mitad de una conversión, al arrancar la grabación vuelve a la cola.

Los archivos se nombran con un uuid y se guardan en `ALMACEN_RAIZ/aaaa/mm/`. El video se borra al terminar, salvo `CONSERVAR_VIDEO=true`.

## Pendiente

- Seguridad (Spring Security) y auditoría con el usuario real
- API del worker: reclamar, latido, entregar resultados
- Migraciones con Flyway al estabilizar el modelo (`JPA_DDL_AUTO=validate`)
