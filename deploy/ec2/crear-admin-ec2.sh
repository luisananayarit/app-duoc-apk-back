#!/usr/bin/env bash
# Master Martini · crea el PRIMER administrador, en la EC2 mm-identidad.
#   sudo bash crear-admin-ec2.sh
# Requisitos: instalar-servicio.sh identidad ya ejecutado, y crear-admin.sh en esta misma carpeta.
# Usa la configuración instalada (/etc/mastermartini/mm-identidad.env): no hay que volver a
# escribir la contraseña de la base ni el JWT_SECRET. Detiene el servicio unos segundos y lo
# vuelve a iniciar al terminar, pase lo que pase.
set -euo pipefail
set +x

[[ $EUID -eq 0 ]] || { echo "Ejecuta con sudo." >&2; exit 1; }
DIR=$(cd "$(dirname "$0")" && pwd)
ENV_FILE=/etc/mastermartini/mm-identidad.env
[[ -f "$ENV_FILE" ]] || { echo "Falta $ENV_FILE: primero sudo bash instalar-servicio.sh identidad" >&2; exit 1; }
[[ -f "$DIR/crear-admin.sh" ]] || { echo "Falta crear-admin.sh en $DIR" >&2; exit 1; }

set -a
# shellcheck disable=SC1090
. "$ENV_FILE"
set +a
export JAR=/opt/mastermartini/mm-identidad.jar

read -rp  'Correo del administrador: ' BOOTSTRAP_ADMIN_EMAIL
read -rp  'Nombre del administrador: ' BOOTSTRAP_ADMIN_NOMBRE
while true; do
    read -rsp 'Contraseña del administrador (6 a 72, con letra y número): ' a; echo
    read -rsp 'Repítela: ' b; echo
    [[ "$a" == "$b" ]] && break
    echo "No coinciden. Otra vez."
done
BOOTSTRAP_ADMIN_PASSWORD=$a
unset a b
export BOOTSTRAP_ADMIN_EMAIL BOOTSTRAP_ADMIN_NOMBRE BOOTSTRAP_ADMIN_PASSWORD

echo "Deteniendo mm-identidad mientras se crea la cuenta..."
systemctl stop mm-identidad
trap 'echo "Iniciando mm-identidad otra vez..."; systemctl start mm-identidad' EXIT

rc=0
bash "$DIR/crear-admin.sh" || rc=$?
exit "$rc"
