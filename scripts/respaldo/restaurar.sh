#!/usr/bin/env bash
# HU-51: restaura un respaldo en una base limpia y muestra los totales de control.
# Uso: restaurar.sh <archivo.dump> <fecha AAAA-MM-DD del ultimo dia completo>
# Variables de la base DESTINO: DESTINO_HOST DESTINO_USER DESTINO_PASSWORD DESTINO_DB
#   opcionales: DESTINO_PORT (5432) y DESTINO_SSLMODE (prefer)
#
# El script ELIMINA la base DESTINO_DB (DROP DATABASE) y la crea de nuevo. Por eso:
#  - pide escribir el nombre de la base antes de borrar (o RESTAURAR_CONFIRMADO=<nombre de la base>
#    para uso sin teclado);
#  - se niega a restaurar sobre la base de origen (DB_HOST y DB_NAME, los de respaldar.sh) salvo
#    que se defina PERMITIR_PRODUCCION=SI. Restaure primero en una base nueva y compare.
# Requiere pg_restore y psql de la version del pg_dump que hizo el respaldo (PostgreSQL 18 para los
# respaldos de Azure). Los totales de control se imprimen con la misma consulta que se corre en
# el origen: scripts/respaldo/totales-control.sql.
set -euo pipefail

if [ "$#" -ne 2 ]; then
  echo "Uso: $0 <archivo.dump> <fecha AAAA-MM-DD del ultimo dia completo>" >&2
  exit 2
fi

ARCHIVO="$1"
DIA="$2"
: "${DESTINO_HOST:?falta DESTINO_HOST}" "${DESTINO_USER:?falta DESTINO_USER}"
: "${DESTINO_PASSWORD:?falta DESTINO_PASSWORD}" "${DESTINO_DB:?falta DESTINO_DB}"
[ -r "$ARCHIVO" ] || { echo "No se puede leer $ARCHIVO" >&2; exit 2; }
[[ "$DIA" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}$ ]] || { echo "La fecha debe ser AAAA-MM-DD" >&2; exit 2; }

if [ "${PERMITIR_PRODUCCION:-}" != "SI" ] \
   && [ "${DB_HOST:-}" = "$DESTINO_HOST" ] && [ "${DB_NAME:-}" = "$DESTINO_DB" ]; then
  echo "DESTINO coincide con la base de origen (DB_HOST/DB_NAME). Restaure en una base nueva," >&2
  echo "por ejemplo DESTINO_DB=sigpan_restaurada, o defina PERMITIR_PRODUCCION=SI si es una" >&2
  echo "recuperacion deliberada." >&2
  exit 3
fi

if [ "${RESTAURAR_CONFIRMADO:-}" != "$DESTINO_DB" ]; then
  echo "Se ELIMINARA la base \"$DESTINO_DB\" en $DESTINO_HOST y se restaurara $ARCHIVO."
  read -r -p "Escriba el nombre de la base para continuar: " respuesta
  [ "$respuesta" = "$DESTINO_DB" ] || { echo "Cancelado: no se borro nada." >&2; exit 1; }
fi

export PGPASSWORD="$DESTINO_PASSWORD" PGSSLMODE="${DESTINO_SSLMODE:-prefer}"
CONEXION=(-h "$DESTINO_HOST" -p "${DESTINO_PORT:-5432}" -U "$DESTINO_USER")

psql "${CONEXION[@]}" -d postgres -v ON_ERROR_STOP=1 -c "DROP DATABASE IF EXISTS \"$DESTINO_DB\";" -c "CREATE DATABASE \"$DESTINO_DB\";"
pg_restore "${CONEXION[@]}" -d "$DESTINO_DB" --no-owner --exit-on-error "$ARCHIVO"
psql "${CONEXION[@]}" -d "$DESTINO_DB" -v dia="$DIA" -f "$(dirname "$0")/totales-control.sql"
