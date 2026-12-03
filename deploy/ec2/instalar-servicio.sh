#!/usr/bin/env bash
# Master Martini · instala un servicio en SU instancia EC2 como servicio systemd.
#   sudo bash instalar-servicio.sh eureka      (en mm-eureka)
#   sudo bash instalar-servicio.sh identidad   (en mm-identidad)
#   sudo bash instalar-servicio.sh contenido   (en mm-contenido)
#   sudo bash instalar-servicio.sh gateway     (en mm-gateway)
#
# Qué hace:
#   1. Comprueba que estás en la instancia correcta y que hay Java 21.
#   2. Deja el .jar en /opt/mastermartini/mm-<servicio>.jar.
#   3. Escribe /etc/mastermartini/mm-<servicio>.env (solo root lo lee). Los secretos
#      (JWT_SECRET, contraseña de la base) se piden por teclado.
#   4. Crea /etc/systemd/system/mm-<servicio>.service: arranca con la instancia,
#      se reinicia si falla y corre con el usuario sin privilegios 'mastermartini'.
#   5. Lo inicia y espera a que escuche en su puerto (y a que se registre en Eureka).
# Se puede repetir (por ejemplo, para subir un .jar nuevo o cambiar un secreto).
set -euo pipefail
set +x

# ---- Infraestructura (sin secretos) --------------------------------------------
EUREKA_IP=172.31.40.62
GATEWAY_IP=172.31.40.46
IDENTIDAD_IP=172.31.45.88
CONTENIDO_IP=172.31.47.157
RDS_HOST=mm-rds.clckwm24i52h.us-east-1.rds.amazonaws.com
S3_BUCKET=video-vb2026
AWS_REGION=us-east-1
EUREKA_URL="http://${EUREKA_IP}:8761/eureka/"

DIR_APP=/opt/mastermartini
DIR_ENV=/etc/mastermartini
USUARIO=mastermartini
JAVA_COMUN="-XX:+UseSerialGC -Xss512k -XX:+ExitOnOutOfMemoryError"
PATRON_DB='^[A-Za-z0-9._@%+=:,-]{12,64}$'
PATRON_JWT='^[A-Za-z0-9+/=_-]{32,128}$'

uso() { echo "Uso: sudo bash $0 eureka|identidad|contenido|gateway" >&2; exit 1; }
[[ $EUID -eq 0 ]] || { echo "Ejecuta con sudo." >&2; exit 1; }
SERVICIO=${1:-}
case "$SERVICIO" in
    eureka)    MI_IP=$EUREKA_IP;    PUERTO=8761; JAR_ORIGEN=eureka-server.jar;     APP=;                  XMX=256m ;;
    identidad) MI_IP=$IDENTIDAD_IP; PUERTO=9096; JAR_ORIGEN=identidad-service.jar; APP=IDENTIDAD-SERVICE; XMX=384m ;;
    contenido) MI_IP=$CONTENIDO_IP; PUERTO=9091; JAR_ORIGEN=contenido-service.jar; APP=CONTENIDO-SERVICE; XMX=384m ;;
    gateway)   MI_IP=$GATEWAY_IP;   PUERTO=9090; JAR_ORIGEN=api-gateway.jar;       APP=API-GATEWAY;       XMX=384m ;;
    *) uso ;;
esac
NOMBRE="mm-$SERVICIO"
JAR="$DIR_APP/$NOMBRE.jar"
ARCHIVO_ENV="$DIR_ENV/$NOMBRE.env"
UNIDAD="/etc/systemd/system/$NOMBRE.service"
DIR_SCRIPT=$(cd "$(dirname "$0")" && pwd)

echo "== Instalando $NOMBRE (puerto $PUERTO)"

# ---- 1. Instancia correcta y Java 21 ------------------------------------------
if ! ip -4 -o addr show | grep -q " ${MI_IP}/"; then
    echo "Esta instancia no tiene la IP privada $MI_IP: no es $NOMBRE. No se cambió nada." >&2
    exit 1
fi
JAVA_BIN=$(command -v java || true)
[[ -n "$JAVA_BIN" ]] || { echo "Falta Java: sudo dnf install -y java-21-amazon-corretto-headless" >&2; exit 1; }
"$JAVA_BIN" -version 2>&1 | grep -q 'version "21' || { echo "Se necesita Java 21." >&2; exit 1; }
JAVA_BIN=$(readlink -f "$JAVA_BIN")

# ---- 2. El .jar ---------------------------------------------------------------
mkdir -p "$DIR_APP"
if [[ -f "$DIR_SCRIPT/$JAR_ORIGEN" ]]; then
    mv -f "$DIR_SCRIPT/$JAR_ORIGEN" "$JAR"
elif [[ -f "$DIR_APP/$JAR_ORIGEN" ]]; then
    mv -f "$DIR_APP/$JAR_ORIGEN" "$JAR"
fi
[[ -f "$JAR" ]] || { echo "No encuentro $JAR ni $DIR_APP/$JAR_ORIGEN. Súbelo con scp." >&2; exit 1; }
if command -v unzip >/dev/null; then
    unzip -tq "$JAR" >/dev/null 2>&1 || { echo "$JAR está dañado o incompleto. Vuelve a subirlo." >&2; exit 1; }
fi
echo "JAR: $JAR ($(du -h "$JAR" | cut -f1))"

if [[ -f "$DIR_APP/.env" ]]; then
    echo "AVISO: existe $DIR_APP/.env de la configuración anterior. Este servicio NO lo usa."
    echo "       Contiene secretos viejos: bórralo con  sudo rm $DIR_APP/.env"
fi

id "$USUARIO" >/dev/null 2>&1 || useradd --system --no-create-home --shell /usr/sbin/nologin "$USUARIO"
chown root:"$USUARIO" "$JAR"
chmod 640 "$JAR"

# ---- 3. Variables de entorno --------------------------------------------------
leer_jwt() {
    local a
    echo
    echo "JWT_SECRET: debe ser EXACTAMENTE el mismo en identidad, contenido y gateway."
    echo "  - En la primera instancia que instales, deja vacío y presiona Enter: se genera uno."
    echo "  - En las otras, pega el mismo valor (no se ve al pegarlo)."
    read -rsp "JWT_SECRET (Enter = generar uno nuevo): " a; echo
    if [[ -z "$a" ]]; then
        a=$(openssl rand -base64 48 | tr -d '\n')
        echo
        echo "------------------------------------------------------------------"
        echo "JWT_SECRET generado. Cópialo SOLO a las otras dos instancias"
        echo "(no lo pegues en chats ni en archivos del proyecto):"
        echo
        echo "  $a"
        echo "------------------------------------------------------------------"
    fi
    [[ "$a" =~ $PATRON_JWT ]] || { echo "JWT_SECRET inválido (32 a 128 caracteres Base64)." >&2; exit 1; }
    JWT=$a
    echo "Huella del JWT_SECRET: $(printf '%s' "$JWT" | sha256sum | cut -c1-12)"
    echo "(debe salir la MISMA huella en las tres instancias)"
}
leer_clave_db() {  # $1 usuario
    local a
    read -rsp "Contraseña de $1 (la que elegiste en crear-bases-rds.sh): " a; echo
    [[ "$a" =~ $PATRON_DB ]] || { echo "Formato inválido (12 a 64 caracteres: letras, números y . _ @ % + = : , -)." >&2; exit 1; }
    CLAVE_DB=$a
}

mkdir -p "$DIR_ENV"
chmod 755 "$DIR_ENV"
TMP_ENV=$(mktemp "$DIR_ENV/.tmp.XXXXXX")
chmod 600 "$TMP_ENV"
trap 'rm -f "$TMP_ENV"' EXIT
{
    echo "# $NOMBRE · generado por instalar-servicio.sh el $(date '+%F %T')"
    echo "SERVER_PORT=$PUERTO"
    echo "SERVER_ADDRESS=0.0.0.0"
    echo "EUREKA_URL=$EUREKA_URL"
    echo "JAVA_OPTS=\"-Xms64m -Xmx$XMX $JAVA_COMUN\""
} > "$TMP_ENV"

case "$SERVICIO" in
    eureka)
        echo "EUREKA_HOSTNAME=$EUREKA_IP" >> "$TMP_ENV"
        ;;
    gateway)
        leer_jwt
        { echo "EUREKA_INSTANCE_IP=$MI_IP"; echo "JWT_SECRET=$JWT"; } >> "$TMP_ENV"
        ;;
    identidad)
        leer_jwt; leer_clave_db identidad_app
        {
            echo "EUREKA_INSTANCE_IP=$MI_IP"
            echo "JWT_SECRET=$JWT"
            echo "DB_URL=jdbc:mysql://$RDS_HOST:3306/master_martini_identidad?sslMode=REQUIRED"
            echo "DB_USERNAME=identidad_app"
            echo "DB_PASSWORD=$CLAVE_DB"
        } >> "$TMP_ENV"
        ;;
    contenido)
        leer_jwt; leer_clave_db contenido_app
        {
            echo "EUREKA_INSTANCE_IP=$MI_IP"
            echo "JWT_SECRET=$JWT"
            echo "DB_URL=jdbc:mysql://$RDS_HOST:3306/master_martini_contenido?sslMode=REQUIRED"
            echo "DB_USERNAME=contenido_app"
            echo "DB_PASSWORD=$CLAVE_DB"
            echo "S3_BUCKET=$S3_BUCKET"
            echo "AWS_REGION=$AWS_REGION"
        } >> "$TMP_ENV"
        ;;
esac
unset JWT CLAVE_DB
mv -f "$TMP_ENV" "$ARCHIVO_ENV"
trap - EXIT
chown root:root "$ARCHIVO_ENV"
chmod 600 "$ARCHIVO_ENV"
echo "Variables escritas en $ARCHIVO_ENV (permisos 600, solo root)."

# ---- 4. Unidad systemd ---------------------------------------------------------
cat > "$UNIDAD" <<UNIT
[Unit]
Description=Master Martini - $SERVICIO
After=network-online.target
Wants=network-online.target

[Service]
Type=simple
User=$USUARIO
Group=$USUARIO
EnvironmentFile=$ARCHIVO_ENV
WorkingDirectory=$DIR_APP
ExecStart=$JAVA_BIN \$JAVA_OPTS -jar $JAR
SuccessExitStatus=143
Restart=on-failure
RestartSec=15
NoNewPrivileges=true
PrivateTmp=true
ProtectSystem=full
ProtectHome=true

[Install]
WantedBy=multi-user.target
UNIT
chmod 644 "$UNIDAD"

# ---- 5. Arranque y verificación -------------------------------------------------
systemctl daemon-reload
systemctl stop "$NOMBRE" 2>/dev/null || true
if ss -ltnp | grep -q ":$PUERTO "; then
    echo "El puerto $PUERTO ya está ocupado por otro proceso (¿configuración anterior?):" >&2
    ss -ltnp | grep ":$PUERTO " >&2
    echo "Detén ese proceso o su servicio y vuelve a ejecutar este script." >&2
    exit 1
fi
systemctl enable --now "$NOMBRE"
echo "Iniciando $NOMBRE (puede tardar 1-2 minutos en t3.micro)..."

escuchando=no
for _ in $(seq 1 60); do
    if ss -ltn | grep -q ":$PUERTO "; then escuchando=si; break; fi
    sleep 3
done
if [[ $escuchando != si ]]; then
    echo "ERROR: $NOMBRE no quedó escuchando en el puerto $PUERTO. Últimas líneas del registro:" >&2
    journalctl -u "$NOMBRE" -n 40 --no-pager | grep -v -i -E 'password|secret' >&2 || true
    exit 1
fi
echo "OK: $NOMBRE escucha en el puerto $PUERTO."

if [[ -n "$APP" ]]; then
    echo "Esperando que se registre en Eureka..."
    for _ in $(seq 1 30); do
        if curl -s -m 5 -H 'Accept: application/json' "${EUREKA_URL}apps/$APP" | grep -qF "$MI_IP"; then
            echo "OK: $APP registrado en Eureka con la IP $MI_IP."
            echo "Registro en vivo:  sudo journalctl -u $NOMBRE -f"
            exit 0
        fi
        sleep 5
    done
    echo "AVISO: $APP aún no aparece en Eureka. ¿Está corriendo mm-eureka? Revisa:" >&2
    echo "  sudo journalctl -u $NOMBRE -n 50 --no-pager" >&2
    exit 1
fi
echo "Registro en vivo:  sudo journalctl -u $NOMBRE -f"
