#!/usr/bin/env bash
# HU-50: respaldo completo y copia a Azure Blob con retencion 7 dias / 4 semanas / 12 meses.
# Requiere: pg_dump, az. Variables: DB_HOST DB_PORT DB_NAME DB_USER DB_PASSWORD
#           AZURE_STORAGE_CONNECTION_STRING RESPALDO_CONTENEDOR (por defecto "respaldos")
set -euo pipefail

CONTENEDOR="${RESPALDO_CONTENEDOR:-respaldos}"
HOY="${RESPALDO_FECHA:-$(TZ=America/El_Salvador date +%F)}"
ARCHIVO="sigpan-${HOY}.dump"

export PGPASSWORD="$DB_PASSWORD" PGSSLMODE="${DB_SSLMODE:-require}"
"${PATH_PG:+$PATH_PG/}pg_dump" -h "$DB_HOST" -p "${DB_PORT:-5432}" -U "$DB_USER" -d "$DB_NAME" -Fc --no-owner -f "$ARCHIVO"
"${PATH_PG:+$PATH_PG/}pg_restore" --list "$ARCHIVO" > /dev/null   # el archivo se puede leer

export AZURE_STORAGE_CONNECTION_STRING
az storage container create -n "$CONTENEDOR" --only-show-errors > /dev/null

subir() {
  az storage blob upload -c "$CONTENEDOR" -f "$ARCHIVO" -n "$1/$ARCHIVO" --overwrite --only-show-errors > /dev/null
  echo "subido $1/$ARCHIVO"
}

subir diario
[ "$(date -d "$HOY" +%u)" = "7" ] && subir semanal   # domingo
[ "$(date -d "$HOY" +%d)" = "01" ] && subir mensual

"$(dirname "$0")/rotar.sh" "$HOY"
