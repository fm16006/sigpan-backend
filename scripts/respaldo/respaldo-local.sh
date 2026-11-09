#!/usr/bin/env bash
# Respaldo de la instalacion local con Docker Compose (sin Azure). Guarda un respaldo completo
# de la base en una carpeta y los totales de control del momento del respaldo.
#
# Se ejecuta desde la carpeta del docker-compose.yml, con el servicio de base de datos arriba:
#   ./backend/scripts/respaldo/respaldo-local.sh [carpeta de destino]      (en sigpan-completo)
#   ./scripts/respaldo/respaldo-local.sh [carpeta de destino]              (en el repositorio backend)
#
# Genera <carpeta>/sigpan-AAAA-MM-DD-HHMMSS.dump (formato personalizado de pg_dump) y
# <archivo>.totales.txt. Conserva los CONSERVAR respaldos mas recientes (7 por defecto).
# Variables opcionales: POSTGRES_USER y POSTGRES_DB (panaderia), SERVICIO_BD (postgres),
# COMPOSE ("docker compose"; con Podman, "podman compose").
# No usa redirecciones binarias (>) del respaldo: funciona igual en Git Bash, WSL y Linux
# (requiere un bash con utilidades GNU: date, head, sort).
set -euo pipefail

COMPOSE="${COMPOSE:-docker compose}"
SERVICIO="${SERVICIO_BD:-postgres}"
USUARIO="${POSTGRES_USER:-panaderia}"
BASE="${POSTGRES_DB:-panaderia}"
DESTINO="${1:-respaldos-locales}"
CONSERVAR="${CONSERVAR:-7}"
AQUI="$(cd "$(dirname "$0")" && pwd)"

if [ -z "$($COMPOSE ps -q "$SERVICIO" 2>/dev/null)" ]; then
  echo "No hay un servicio '$SERVICIO' en marcha. Ejecute este script desde la carpeta del" >&2
  echo "docker-compose.yml, con el sistema levantado (docker compose up -d)." >&2
  exit 1
fi

mkdir -p "$DESTINO"
SELLO="$(date +%F-%H%M%S)"
ARCHIVO="$DESTINO/sigpan-$SELLO.dump"
TOTALES="$ARCHIVO.totales.txt"
trap 'rm -f "$ARCHIVO" "$TOTALES"' ERR

$COMPOSE exec -T "$SERVICIO" pg_dump -U "$USUARIO" -d "$BASE" -Fc --no-owner -f /tmp/sigpan.dump
$COMPOSE cp "$SERVICIO:/tmp/sigpan.dump" "$ARCHIVO"
$COMPOSE exec -T "$SERVICIO" pg_restore --list /tmp/sigpan.dump > /dev/null   # el archivo se puede leer
$COMPOSE exec -T "$SERVICIO" rm -f /tmp/sigpan.dump

DIA="$(date +%F)"
{
  echo "dia: $DIA"
  $COMPOSE exec -T "$SERVICIO" psql -U "$USUARIO" -d "$BASE" -v ON_ERROR_STOP=1 -v dia="$DIA" -f - < "$AQUI/totales-control.sql"
} > "$TOTALES"

# Rotacion: se borran los respaldos mas antiguos que los CONSERVAR mas recientes.
ls -1 "$DESTINO"/sigpan-*.dump 2>/dev/null | sort | head -n "-$CONSERVAR" | while read -r viejo; do
  rm -f -- "$viejo" "$viejo.totales.txt"
done

echo "Respaldo: $ARCHIVO ($(wc -c < "$ARCHIVO" | tr -d ' ') bytes)"
echo "Totales de control: $TOTALES"
