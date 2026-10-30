#!/usr/bin/env bash
# HU-51: restaura un respaldo en una base limpia y muestra los totales de control.
# Uso: restaurar.sh <archivo.dump> <fecha AAAA-MM-DD del ultimo dia completo>
# Variables de la base DESTINO: DESTINO_HOST DESTINO_PORT DESTINO_DB DESTINO_USER DESTINO_PASSWORD
set -euo pipefail

ARCHIVO="$1"
DIA="$2"
export PGPASSWORD="$DESTINO_PASSWORD" PGSSLMODE="${DESTINO_SSLMODE:-prefer}"
CONEXION=(-h "$DESTINO_HOST" -p "${DESTINO_PORT:-5432}" -U "$DESTINO_USER")

psql "${CONEXION[@]}" -d postgres -v ON_ERROR_STOP=1 -c "DROP DATABASE IF EXISTS \"$DESTINO_DB\";" -c "CREATE DATABASE \"$DESTINO_DB\";"
pg_restore "${CONEXION[@]}" -d "$DESTINO_DB" --no-owner --exit-on-error "$ARCHIVO"
psql "${CONEXION[@]}" -d "$DESTINO_DB" -v dia="$DIA" -f "$(dirname "$0")/totales-control.sql"
