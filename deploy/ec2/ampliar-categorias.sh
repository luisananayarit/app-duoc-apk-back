#!/usr/bin/env bash
# Master Martini · amplía las categorías de video en RDS (una vez, en la EC2 mm-identidad):
#   bash ~/ec2/ampliar-categorias.sh
# Pide la contraseña del usuario maestro de RDS por teclado (no queda guardada).
set -euo pipefail
set +x

RDS_HOST=mm-rds.clckwm24i52h.us-east-1.rds.amazonaws.com
DIR=$(cd "$(dirname "$0")" && pwd)
SQL="$DIR/sql/03_ampliar_categorias_video.sql"
[[ -f "$SQL" ]] || { echo "Falta $SQL" >&2; exit 1; }
command -v mysql >/dev/null || { echo "Falta el cliente MySQL: sudo dnf install -y mariadb105" >&2; exit 1; }

read -rsp "Contraseña del usuario maestro 'admin' de RDS: " MYSQL_PWD; echo
export MYSQL_PWD
mysql -h "$RDS_HOST" -u admin --ssl --default-character-set=utf8mb4 < "$SQL"
echo "Categorías actualizadas. Regla vigente:"
mysql -h "$RDS_HOST" -u admin --ssl --default-character-set=utf8mb4 -N -e   "SELECT CHECK_CLAUSE FROM information_schema.CHECK_CONSTRAINTS WHERE CONSTRAINT_SCHEMA='master_martini_contenido' AND CONSTRAINT_NAME='ck_video_categoria';"
unset MYSQL_PWD
