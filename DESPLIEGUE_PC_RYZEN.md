# Puesta en marcha en el PC Ryzen (todo en un solo equipo)

En el piloto, todo corre dentro de Ubuntu (WSL2) en el PC Ryzen:

| Parte | Dónde queda | Servicio |
|---|---|---|
| MySQL | Ubuntu | `mysql` |
| Portal: API y páginas web en el puerto 8080 | `/opt/transcriptor` (programa y `.env`), `/srv/transcriptor` (audios) | `transcriptor-portal` |
| Worker: transcripción, hablantes e IA en la GPU | `~/transcripcion/transcriptor_prototipo` | `transcriptor-worker` |

Relatoría entra desde sus PCs a `http://<IP del Ryzen>:8080`. El worker habla con el portal por
`127.0.0.1`, y el portal no deja usar la API del worker desde otro equipo (`WORKER_SOLO_LOCAL=true`).

**Lo único que hay que llevar a mano** es el valor de `HF_TOKEN`, el token de Hugging Face de la
cuenta que aceptó las condiciones de pyannote. Lo demás se crea en el PC. No copies los `.env` de la
laptop: están hechos para ella.

Todos los comandos van en la terminal de Ubuntu, salvo los que dicen **PowerShell**.

Los comandos de PowerShell que nombran la distribución usan `Ubuntu`. Si `wsl -l -v` muestra otro
nombre, usa ese. Si olvidaste la contraseña de tu usuario de Ubuntu (la que pide `sudo`), cámbiala
desde PowerShell con `wsl -d Ubuntu -u root passwd <usuario>`. Por AnyDesk conviene una contraseña
solo con letras y números: los símbolos pueden llegar cambiados si los teclados no coinciden.

## 0. Comprobar la base

Ya deberían estar instalados WSL2 con Ubuntu 24.04 y systemd, Docker Engine dentro de Ubuntu y
NVIDIA Container Toolkit. Para comprobarlo:

```bash
systemctl is-system-running                      # running o degraded
docker run --rm --gpus all ubuntu nvidia-smi     # debe mostrar la RTX 5080
```

## 1. Red y memoria de WSL (PowerShell, en Windows)

Crea o edita `%UserProfile%\.wslconfig`:

```ini
[wsl2]
networkingMode=mirrored
memory=26GB
swap=16GB
```

- `networkingMode=mirrored` hace que Ubuntu use la misma IP que Windows. Sin esto, los PCs de
  Relatoría no llegan al portal.
- `memory=26GB` es para un PC con 32 GB de RAM. Con 64 GB, pon `memory=56GB`.

Aplica los cambios y vuelve a abrir Ubuntu:

```powershell
wsl --shutdown
```

## 2. Programas en Ubuntu

```bash
sudo apt update
sudo apt install -y git curl openjdk-21-jdk-headless mysql-server ffmpeg libreoffice-writer-nogui fonts-liberation
curl -fsSL https://deb.nodesource.com/setup_24.x | sudo -E bash -
sudo apt install -y nodejs
```

Comprobar:

```bash
java -version          # 21
node -v                # v24.x
systemctl is-active mysql
ffmpeg -version | head -1
soffice --version
```

`fonts-liberation` es necesario: la plantilla usa Arial y Linux no la trae. Liberation Sans ocupa
lo mismo, así el PDF sale con los mismos saltos de línea que el Word.

## 3. Código

En el disco de Linux (`~`), no en `/mnt/c` ni `/mnt/d`, porque leer archivos de Windows desde Ubuntu
es muy lento:

```bash
cd ~
git clone --recurse-submodules https://github.com/arkezam/transcriptor_csjp_mvp.git transcripcion
```

Si ya lo habías clonado: `cd ~/transcripcion && git pull && git submodule update --init`.

Si el repositorio es privado, GitHub pide tu usuario y un token de acceso, no la contraseña.

## 4. Base de datos

```bash
CLAVE=$(openssl rand -hex 24); echo "$CLAVE"     # anótala: va en el .env del portal
sudo mysql -e "CREATE DATABASE IF NOT EXISTS transcriptor CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
  CREATE USER IF NOT EXISTS 'transcriptor'@'localhost' IDENTIFIED BY '$CLAVE';
  ALTER USER 'transcriptor'@'localhost' IDENTIFIED BY '$CLAVE';
  GRANT ALL PRIVILEGES ON transcriptor.* TO 'transcriptor'@'localhost';"
```

`sudo` pide la contraseña de tu usuario de Ubuntu, no la de Windows. Se puede repetir sin problema:
cada vez deja la clave nueva, que es la que va en `DB_CLAVE`. Las tablas las crea el portal al arrancar.

## 5. Portal

```bash
cd ~/transcripcion
sudo bash deploy/instalar-portal.sh       # la primera vez crea /opt/transcriptor/.env y se detiene
sudo nano /opt/transcriptor/.env          # DB_CLAVE=<la clave del paso 4>
sudo bash deploy/instalar-portal.sh       # compila, instala y arranca
```

- **Compilar la primera vez tarda varios minutos:** se descargan las dependencias de Maven y de npm.
- **Comprobar:** abre `http://localhost:8080` en el navegador de Windows del mismo PC. Debe aparecer
  la bandeja.
- **Registro:** `journalctl -u transcriptor-portal -f`.

Los demás valores de `/opt/transcriptor/.env` (nombre de la sala, corte, cargos en femenino) están
explicados en el mismo archivo.

## 6. Pipeline y modelos

```bash
cd ~/transcripcion/transcriptor_prototipo
cp .env.example .env && nano .env
```

Descomenta los bloques «Perfil GPU» y «LLM» y deja estos valores. Si una variable aparece dos
veces, vale la última:

```
HF_TOKEN=<tu token>
COMPOSE_PATH_SEPARATOR=:
COMPOSE_FILE=docker-compose.yml:docker-compose.gpu.yml
TORCH_INDEX_URL=https://pypi.org/simple
ASR_SPLIT_MIN=5
MEM_LIMIT=20g
LLM_ARCHIVO=qwen3.5-9b-q8_0.gguf
LLM_CONTEXTO=32768
```

Construir las imágenes y descargar el modelo de lenguaje (9,5 GB):

```bash
docker compose build merge asr diar
docker pull ghcr.io/ggml-org/llama.cpp:server-cuda
mkdir -p models/llm
curl -L -o models/llm/qwen3.5-9b-q8_0.gguf \
  https://huggingface.co/unsloth/Qwen3.5-9B-GGUF/resolve/main/Qwen3.5-9B-Q8_0.gguf
```

Probar que el modelo de lenguaje carga en la GPU (paso 2 de [worker/README.md](transcriptor_prototipo/worker/README.md)):

```bash
docker compose --profile llm up -d llm
docker compose --profile llm logs -f llm     # esperar «server is listening»
curl -s 127.0.0.1:8081/health                # {"status":"ok"}
docker compose --profile llm stop llm
```

La RTX 5080 es más nueva que la tarjeta de la laptop. Si el registro dice que no encuentra la GPU,
la imagen no la soporta: prueba otra etiqueta en `LLM_IMAGEN_GPU`. Cuando funcione, deja fija esa
etiqueta.

## 7. Worker

```bash
cd ~/transcripcion/transcriptor_prototipo
cp worker/worker.env.example worker/worker.env && nano worker/worker.env
```

```
SERVIDOR_URL=http://127.0.0.1:8080
WORKER_ID=ryzen-01
```

```bash
python3 -m worker --diagnostico
```

**Prueba con un audio.** Sube en el portal un audio de prueba y procésalo a la vista:

```bash
python3 -m worker --una-vez --debug
```

El primer trabajo descarga Canary y pyannote (unos 6 GB). Cuando termine:
- pon `HF_HUB_OFFLINE=1` en el `.env` del pipeline, para que no vuelva a conectarse a internet;
- instala el worker como servicio:

```bash
sudo ./worker/instalar.sh
journalctl -u transcriptor-worker -f
```

Cuando la clasificación con IA funcione bien, puedes poner `IA_ANALISIS_AUTOMATICO=true` en
`/opt/transcriptor/.env` y reiniciar el portal con `sudo systemctl restart transcriptor-portal`. Así,
al confirmar la última voz, la clasificación con IA se pide sola.

## 8. Arranque con Windows (PowerShell como administrador)

Los servicios viven en Ubuntu, que solo se inicia cuando algo lo llama. Esta tarea lo arranca al
encender el PC, sin iniciar sesión. Cambia `Ubuntu` por el nombre que muestra `wsl -l -v` si es otro
(por ejemplo `Ubuntu-24.04`):

```powershell
$a = New-ScheduledTaskAction -Execute "wsl.exe" -Argument "-d Ubuntu --exec sleep infinity"
$t = New-ScheduledTaskTrigger -AtStartup
Register-ScheduledTask -TaskName "WSL portal y worker" -Action $a -Trigger $t -User "$env:USERNAME" -Password "<tu clave de Windows>" -RunLevel Highest
```

Si Windows Update reinicia el PC a mitad de una transcripción, no se pierde nada: el trabajo vuelve
a la cola y el worker lo retoma al arrancar.

## 9. Acceso desde los PCs de Relatoría (PowerShell como administrador)

Con `networkingMode=mirrored`, el portal escucha en la IP del PC Ryzen. Falta abrir el puerto en el
firewall de WSL, **solo para los PCs de Relatoría**: el portal todavía no pide usuario ni contraseña.

```powershell
New-NetFirewallHyperVRule -Name "PortalActas" -DisplayName "Portal de actas 8080" -Direction Inbound `
  -VMCreatorId "{40E0AC32-46A5-438A-A0B2-2B479E8F2E90}" -Protocol TCP -LocalPorts 8080 `
  -RemoteAddresses 192.168.1.21,192.168.1.22     # las IP de los PCs de Relatoría
```

Si desde otro PC todavía no responde, agrega la misma regla en el firewall de Windows:

```powershell
New-NetFirewallRule -DisplayName "Portal de actas 8080" -Direction Inbound -Protocol TCP -LocalPort 8080 `
  -RemoteAddress 192.168.1.21,192.168.1.22 -Action Allow
```

La IP del PC Ryzen sale con `ipconfig`. Relatoría entra a `http://<esa IP>:8080`. Conviene pedir a
soporte técnico que esa IP sea fija.

## 10. Operación

| Para | Comando |
|---|---|
| Ver el portal | `journalctl -u transcriptor-portal -f` |
| Ver el worker | `journalctl -u transcriptor-worker -f` |
| Reiniciar | `sudo systemctl restart transcriptor-portal` · `sudo systemctl restart transcriptor-worker` |
| Actualizar | `cd ~/transcripcion && git pull && git submodule update --init && sudo bash deploy/instalar-portal.sh`. Si cambió el pipeline: `cd transcriptor_prototipo && docker compose build merge asr diar && sudo systemctl restart transcriptor-worker` |

**Respaldo.** La base y los audios están solo en este PC. Copia los respaldos a un disco externo o
a un servidor de la Corte:

```bash
sudo mysqldump transcriptor | gzip > ~/respaldo-$(date +%F).sql.gz
sudo tar czf ~/audios-$(date +%F).tgz -C /srv/transcriptor almacen
```

Cada hora de audio ocupa entre 50 y 60 MB (FLAC).

## Comprobación después de reiniciar

1. Reinicia Windows y no inicies sesión.
2. Entra por AnyDesk y, en PowerShell, `wsl -l -v` debe mostrar Ubuntu en ejecución.
3. En Ubuntu: `systemctl status mysql transcriptor-portal transcriptor-worker`, los tres activos.
4. Desde un PC de Relatoría, `http://<IP del Ryzen>:8080` abre la bandeja.
