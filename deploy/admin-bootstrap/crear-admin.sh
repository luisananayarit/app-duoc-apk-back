#!/usr/bin/env bash
# Crea el PRIMER administrador de Master Martini, una sola vez.
# Se ejecuta en la EC2 de Identidad (o en un PC con acceso a la base), con el
# servicio normal de Identidad DETENIDO. Ver README.md de esta carpeta.
#
# Variables requeridas (no las escribas en archivos versionados):
#   JAR                      ruta del identidad-service-*.jar
#   DB_URL                   jdbc:mysql://<host>:3306/master_martini_identidad?sslMode=REQUIRED
#   DB_USERNAME DB_PASSWORD  usuario de la aplicación (identidad_app)
#   JWT_SECRET               el mismo del servicio normal (mínimo 32 bytes)
#   BOOTSTRAP_ADMIN_EMAIL BOOTSTRAP_ADMIN_NOMBRE BOOTSTRAP_ADMIN_PASSWORD
# Códigos de salida: 0 creado · 2 omitido (ya existe un administrador o el correo) · 1 error.
set -euo pipefail
set +x
for key in JAR DB_URL DB_USERNAME DB_PASSWORD JWT_SECRET \
           BOOTSTRAP_ADMIN_EMAIL BOOTSTRAP_ADMIN_NOMBRE BOOTSTRAP_ADMIN_PASSWORD; do
    [[ -n ${!key:-} ]] || { echo "Falta $key" >&2; exit 1; }
    export "${key?}"
done
[[ -f $JAR ]] || { echo "No existe el JAR indicado" >&2; exit 1; }

log=$(mktemp)
# Escucha solo en loopback y sin Eureka: el proceso temporal no recibe tráfico.
SPRING_PROFILES_ACTIVE=bootstrap-admin BOOTSTRAP_ADMIN_ENABLED=true \
SERVER_ADDRESS=127.0.0.1 EUREKA_CLIENT_ENABLED=false \
SPRING_JPA_HIBERNATE_DDL_AUTO=validate SPRING_SQL_INIT_MODE=never \
    java -jar "$JAR" >"$log" 2>&1 &
pid=$!
cleanup() {
    status=$?
    kill "$pid" 2>/dev/null || true
    wait "$pid" 2>/dev/null || true
    rm -f "$log"
    exit "$status"
}
trap cleanup EXIT

deadline=$((SECONDS + 180))
while (( SECONDS < deadline )); do
    if grep -q 'Inicialización administrativa completada.' "$log"; then
        echo 'Administrador creado.'; exit 0
    fi
    if grep -q 'Inicialización omitida' "$log"; then
        echo 'Omitido: ya existe un administrador o esa cuenta. No se modificó nada.'; exit 2
    fi
    kill -0 "$pid" 2>/dev/null || break
    sleep 1
done
echo 'No se confirmó el resultado. Revisa la conexión a la base antes de reintentar.' >&2
grep -E 'ERROR|IllegalStateException' "$log" | grep -v -i password | tail -n 5 >&2 || true
exit 1
