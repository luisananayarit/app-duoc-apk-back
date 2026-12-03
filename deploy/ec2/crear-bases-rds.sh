#!/usr/bin/env bash
# Master Martini · crea en RDS las bases, tablas y usuarios de la aplicación.
# Se ejecuta UNA vez, en la EC2 mm-identidad (tiene el cliente MySQL y acceso a RDS):
#   bash crear-bases-rds.sh
# Necesita la carpeta sql/ al lado, con los 4 scripts de identidad y contenido.
# Las contraseñas se piden por teclado: no quedan en archivos ni en el historial.
# Se puede repetir sin romper nada: lo que ya existe se deja como está
# (solo se actualizan las contraseñas de identidad_app y contenido_app).
set -euo pipefail
set +x

RDS_HOST=mm-rds.clckwm24i52h.us-east-1.rds.amazonaws.com
RDS_ADMIN=admin
DIR=$(cd "$(dirname "$0")" && pwd)
SQL="$DIR/sql"
PATRON='^[A-Za-z0-9._@%+=:,-]{12,64}$'

for f in 01_crear_base_identidad.sql 02_crear_tabla_users.sql \
         01_crear_base_contenido.sql 02_crear_tabla_video.sql; do
    [[ -f "$SQL/$f" ]] || { echo "Falta $SQL/$f" >&2; exit 1; }
done
command -v mysql >/dev/null || { echo "Falta el cliente MySQL: sudo dnf install -y mariadb105" >&2; exit 1; }

leer_clave() {  # $1 = descripción. Deja el valor en CLAVE.
    local a b
    while true; do
        read -rsp "$1: " a; echo
        read -rsp "Repítela: " b; echo
        if [[ "$a" != "$b" ]]; then echo "No coinciden. Otra vez."; continue; fi
        if [[ ! "$a" =~ $PATRON ]]; then
            echo "Usa de 12 a 64 caracteres: letras, números y . _ @ % + = : , -"
            continue
        fi
        CLAVE=$a
        return
    done
}

read -rsp "Contraseña del usuario maestro '$RDS_ADMIN' de RDS: " MYSQL_PWD; echo
export MYSQL_PWD
mysql_rds() { mysql -h "$RDS_HOST" -u "$RDS_ADMIN" --ssl --default-character-set=utf8mb4 "$@"; }

echo "Probando la conexión con RDS..."
mysql_rds -N -e "SELECT VERSION();" >/dev/null || { echo "No se pudo conectar. Revisa la contraseña y el grupo sg-mm-rds." >&2; exit 1; }
echo "Conexión correcta."

echo
echo "Ahora elige las contraseñas de los usuarios de la aplicación."
echo "Guárdalas en tu gestor de contraseñas: se vuelven a pedir al instalar Identidad y Contenido."
leer_clave "Contraseña nueva para identidad_app"; CLAVE_IDENTIDAD=$CLAVE
leer_clave "Contraseña nueva para contenido_app"; CLAVE_CONTENIDO=$CLAVE
unset CLAVE

existe_tabla() {  # $1 base, $2 tabla
    mysql_rds -N -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='$1' AND table_name='$2';"
}

echo
echo "Creando bases y tablas..."
mysql_rds < "$SQL/01_crear_base_identidad.sql"
if [[ $(existe_tabla master_martini_identidad users) == 0 ]]; then
    mysql_rds master_martini_identidad < "$SQL/02_crear_tabla_users.sql"
    echo "  master_martini_identidad.users: creada"
else
    echo "  master_martini_identidad.users: ya existía (sin cambios)"
fi

mysql_rds < "$SQL/01_crear_base_contenido.sql"
if [[ $(existe_tabla master_martini_contenido video) == 0 ]]; then
    mysql_rds master_martini_contenido < "$SQL/02_crear_tabla_video.sql"
    echo "  master_martini_contenido.video: creada"
else
    echo "  master_martini_contenido.video: ya existía (sin cambios)"
fi

echo "Creando usuarios de la aplicación (solo leer y escribir filas, con TLS obligatorio)..."
# Las contraseñas viajan por la entrada estándar, no como argumentos visibles en 'ps'.
mysql_rds <<SQL
CREATE USER IF NOT EXISTS 'identidad_app'@'%' IDENTIFIED BY '${CLAVE_IDENTIDAD}' REQUIRE SSL;
ALTER USER 'identidad_app'@'%' IDENTIFIED BY '${CLAVE_IDENTIDAD}' REQUIRE SSL;
GRANT SELECT, INSERT, UPDATE, DELETE ON master_martini_identidad.* TO 'identidad_app'@'%';

CREATE USER IF NOT EXISTS 'contenido_app'@'%' IDENTIFIED BY '${CLAVE_CONTENIDO}' REQUIRE SSL;
ALTER USER 'contenido_app'@'%' IDENTIFIED BY '${CLAVE_CONTENIDO}' REQUIRE SSL;
GRANT SELECT, INSERT, UPDATE, DELETE ON master_martini_contenido.* TO 'contenido_app'@'%';
SQL
unset CLAVE_IDENTIDAD CLAVE_CONTENIDO

echo
echo "Resultado:"
mysql_rds -e "SHOW TABLES FROM master_martini_identidad; SHOW TABLES FROM master_martini_contenido;
              SHOW GRANTS FOR 'identidad_app'@'%'; SHOW GRANTS FOR 'contenido_app'@'%';"
unset MYSQL_PWD
echo
echo "Listo. Siguiente paso: instalar Eureka (GUIA_DESPLIEGUE.md, paso 4)."
