#!/usr/bin/env bash
# Compila el backend y el portal web y los instala como servicio de systemd (Ubuntu en WSL o nativo).
# Uso, desde la raíz del repositorio:  sudo bash deploy/instalar-portal.sh [usuario]
# Volver a ejecutarlo después de un git pull actualiza el portal. Los datos y el .env no se tocan.
set -euo pipefail
cd "$(dirname "$0")/.."
RAIZ="$(pwd)"
USUARIO="${1:-${SUDO_USER:-}}"
DESTINO=/opt/transcriptor
DATOS=/srv/transcriptor

falta() { echo "FALTA: $*" >&2; exit 1; }
[ "$(id -u)" -eq 0 ] || falta "ejecutar con sudo: sudo bash deploy/instalar-portal.sh"
{ [ -n "$USUARIO" ] && [ "$USUARIO" != root ]; } || falta "indica el usuario que correrá el portal (no root): sudo bash deploy/instalar-portal.sh <usuario>"
id "$USUARIO" >/dev/null 2>&1 || falta "no existe el usuario $USUARIO"
[ -d /run/systemd/system ] || falta "systemd no está activo. En WSL: [boot] systemd=true en /etc/wsl.conf y wsl --shutdown"
command -v java >/dev/null || falta "Java 21: sudo apt install -y openjdk-21-jdk-headless"
java -version 2>&1 | grep -qE 'version "2[1-9]' || falta "se necesita Java 21 o superior: sudo apt install -y openjdk-21-jdk-headless"
command -v npm >/dev/null || falta "Node.js 24 (DESPLIEGUE_PC_RYZEN.md, paso 2)"
systemctl is-active --quiet mysql || falta "MySQL no está corriendo: sudo apt install -y mysql-server"
command -v ffmpeg >/dev/null || echo "AVISO: falta FFmpeg (sudo apt install -y ffmpeg): no se podrán subir videos." >&2
command -v soffice >/dev/null || echo "AVISO: falta LibreOffice (sudo apt install -y libreoffice-writer-nogui fonts-liberation): no habrá PDF." >&2

install -d -o "$USUARIO" -m 750 "$DESTINO" "$DATOS" "$DATOS/almacen" "$DATOS/trabajo"
if [ ! -f "$DESTINO/.env" ]; then
  install -m 600 -o "$USUARIO" deploy/portal.env.example "$DESTINO/.env"
  echo "Se creó $DESTINO/.env: pon la clave de MySQL en DB_CLAVE (sudo nano $DESTINO/.env) y vuelve a ejecutar este script."
  exit 1
fi
grep -qE '^DB_CLAVE=.+' "$DESTINO/.env" || falta "DB_CLAVE está vacío en $DESTINO/.env"
chown "$USUARIO" "$DESTINO/.env"
chmod 600 "$DESTINO/.env"

echo "== Compilando el backend"
sudo -u "$USUARIO" -H bash -c "cd '$RAIZ/transcriptor_backend' && bash ./mvnw -B -q package -DskipTests"
echo "== Compilando el portal web"
sudo -u "$USUARIO" -H bash -c "cd '$RAIZ/transcriptor_frontend' && npm ci --no-audit --no-fund && npm run build"

echo "== Instalando en $DESTINO"
JAR=$(ls "$RAIZ"/transcriptor_backend/target/transcriptor-*.jar | grep -v '\.original$' | head -1)
install -m 640 -o "$USUARIO" "$JAR" "$DESTINO/transcriptor.jar"
rm -rf "$DESTINO/front.nuevo"
cp -r "$RAIZ/transcriptor_frontend/dist/transcriptor-frontend/browser" "$DESTINO/front.nuevo"
chown -R "$USUARIO" "$DESTINO/front.nuevo"
rm -rf "$DESTINO/front" && mv "$DESTINO/front.nuevo" "$DESTINO/front"

sed -e "s|@USUARIO@|$USUARIO|g" -e "s|@DESTINO@|$DESTINO|g" deploy/transcriptor-portal.service \
  > /etc/systemd/system/transcriptor-portal.service
systemctl daemon-reload
systemctl enable transcriptor-portal >/dev/null
systemctl restart transcriptor-portal

PUERTO=$(grep -E '^PUERTO=' "$DESTINO/.env" | cut -d= -f2)
PUERTO=${PUERTO:-8080}
echo -n "== Esperando al portal"
for _ in $(seq 1 60); do
  if curl -fs "http://127.0.0.1:$PUERTO/actuator/health" >/dev/null 2>&1; then
    echo; echo "Portal en marcha: http://127.0.0.1:$PUERTO  ·  registro: journalctl -u transcriptor-portal -f"
    exit 0
  fi
  echo -n "."; sleep 3
done
echo; echo "El portal no respondió en 3 minutos. Revisa: journalctl -u transcriptor-portal -n 80" >&2
exit 1
