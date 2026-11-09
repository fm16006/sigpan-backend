#!/usr/bin/env bash
# Restaura en la instalacion local con Docker Compose un respaldo hecho con respaldo-local.sh.
# REEMPLAZA TODO el contenido de la base local (DROP DATABASE y CREATE DATABASE): lo que se
# registro despues del respaldo se pierde.
#
# Uso, desde la carpeta del docker-compose.yml, con el sistema levantado:
#   ./backend/scripts/respaldo/restauracion-local.sh respaldos-locales/sigpan-AAAA-MM-DD-HHMMSS.dump
#
# Orden de las operaciones (nada se borra antes de la validacion):
#   1. Valida el archivo con pg_restore --list. Si no es un respaldo legible, termina con codigo 5
#      sin tocar la base ni la API.
#   2. Pide confirmacion (escribir el nombre de la base).
#   3. Hace un respaldo previo automatico en respaldos-locales/previos/.
#   4. Detiene la API, recrea la base y restaura. Si la restauracion falla, intenta volver al
#      respaldo previo y termina con codigo 6.
#   5. Compara los totales de control con los guardados al respaldar (codigo 4 si difieren).
# La API se vuelve a iniciar en cualquier salida (exito, error o Ctrl+C), si este script la detuvo.
# Si no existe <archivo>.totales.txt, solo muestra los totales actuales.
# Variables opcionales: POSTGRES_USER y POSTGRES_DB (panaderia), SERVICIO_BD (postgres),
# SERVICIO_API (api), COMPOSE ("docker compose"), RESTAURAR_CONFIRMADO=<nombre de la base> (sin teclado).
set -euo pipefail

if [ "$#" -ne 1 ]; then
  echo "Uso: $0 <archivo.dump>" >&2
  exit 2
fi

ARCHIVO="$1"
COMPOSE="${COMPOSE:-docker compose}"
SERVICIO="${SERVICIO_BD:-postgres}"
API="${SERVICIO_API:-api}"
USUARIO="${POSTGRES_USER:-panaderia}"
BASE="${POSTGRES_DB:-panaderia}"
TOTALES="$ARCHIVO.totales.txt"
AQUI="$(cd "$(dirname "$0")" && pwd)"
TEMP_DESTINO="/tmp/sigpan-restaurar.dump"
TEMP_PREVIO="/tmp/sigpan-previo.dump"
API_DETENIDA=0
ACTUALES=""

limpiar() {
  local estado=$?
  trap - EXIT
  [ -n "$ACTUALES" ] && rm -f "$ACTUALES"
  $COMPOSE exec -T "$SERVICIO" rm -f "$TEMP_DESTINO" "$TEMP_PREVIO" > /dev/null 2>&1 || true
  if [ "$API_DETENIDA" = "1" ]; then
    $COMPOSE start "$API" > /dev/null 2>&1 || echo "AVISO: no se pudo iniciar la API; ejecute: $COMPOSE start $API" >&2
  fi
  exit "$estado"
}
trap limpiar EXIT
trap 'exit 130' INT TERM

[ -r "$ARCHIVO" ] || { echo "No se puede leer $ARCHIVO" >&2; exit 2; }
if [ -z "$($COMPOSE ps -q "$SERVICIO" 2>/dev/null)" ]; then
  echo "No hay un servicio '$SERVICIO' en marcha. Ejecute este script desde la carpeta del" >&2
  echo "docker-compose.yml, con el sistema levantado (docker compose up -d)." >&2
  exit 1
fi

# 1. Validar el archivo ANTES de tocar nada.
$COMPOSE cp "$ARCHIVO" "$SERVICIO:$TEMP_DESTINO" > /dev/null 2>&1
if ! $COMPOSE exec -T "$SERVICIO" pg_restore --list "$TEMP_DESTINO" > /dev/null 2>&1; then
  echo "El archivo no es un respaldo legible (pg_restore --list falla): $ARCHIVO" >&2
  echo "No se modifico nada: la base y la API siguen como estaban." >&2
  exit 5
fi

# 2. Confirmar.
if [ "${RESTAURAR_CONFIRMADO:-}" != "$BASE" ]; then
  echo "Se ELIMINARA la base \"$BASE\" de esta instalacion y se restaurara $ARCHIVO."
  read -r -p "Escriba el nombre de la base para continuar: " respuesta
  [ "$respuesta" = "$BASE" ] || { echo "Cancelado: no se borro nada." >&2; exit 1; }
fi

# 3. Respaldo previo automatico.
SALIDA_PREVIO="$("$AQUI/respaldo-local.sh" "respaldos-locales/previos" 2>/dev/null)" \
  || { echo "No se pudo hacer el respaldo previo; no se modifico nada." >&2; exit 7; }
PREVIO="$(printf '%s\n' "$SALIDA_PREVIO" | sed -n 's/^Respaldo: \(.*\) (.* bytes)$/\1/p')"
[ -r "$PREVIO" ] || { echo "No se encontro el respaldo previo; no se modifico nada." >&2; exit 7; }
echo "Respaldo previo: $PREVIO"

restaurar_en_base() {  # $1: ruta del .dump dentro del contenedor
  $COMPOSE exec -T "$SERVICIO" psql -U "$USUARIO" -d postgres -v ON_ERROR_STOP=1 \
    -c "DROP DATABASE IF EXISTS \"$BASE\" WITH (FORCE);" -c "CREATE DATABASE \"$BASE\";" || return 1
  $COMPOSE exec -T "$SERVICIO" pg_restore -U "$USUARIO" -d "$BASE" --no-owner --exit-on-error "$1" || return 1
}

# 4. Detener la API y restaurar.
API_DETENIDA=1
$COMPOSE stop "$API" > /dev/null 2>&1 || true
if ! restaurar_en_base "$TEMP_DESTINO"; then
  echo "La restauracion fallo. Se intenta volver al respaldo previo ($PREVIO)." >&2
  $COMPOSE cp "$PREVIO" "$SERVICIO:$TEMP_PREVIO" > /dev/null 2>&1
  if restaurar_en_base "$TEMP_PREVIO"; then
    echo "Se recupero el estado anterior a la restauracion." >&2
  else
    echo "No se pudo recuperar el estado anterior. Restaure a mano: $PREVIO" >&2
  fi
  exit 6
fi

# 5. Totales de control.
if [ -r "$TOTALES" ]; then
  DIA="$(sed -n '1s/^dia: //p' "$TOTALES")"
else
  DIA="$(date +%F)"
fi
ACTUALES="$(mktemp)"
{
  echo "dia: $DIA"
  $COMPOSE exec -T "$SERVICIO" psql -U "$USUARIO" -d "$BASE" -v ON_ERROR_STOP=1 -v dia="$DIA" -f - < "$AQUI/totales-control.sql"
} > "$ACTUALES"

cat "$ACTUALES"
if [ -r "$TOTALES" ]; then
  if diff -q <(tr -d '\r' < "$TOTALES") <(tr -d '\r' < "$ACTUALES") > /dev/null; then
    echo "RESULTADO: los totales de control coinciden con los del respaldo."
  else
    echo "RESULTADO: los totales NO coinciden. Diferencias (respaldo < > restaurado):"
    diff <(tr -d '\r' < "$TOTALES") <(tr -d '\r' < "$ACTUALES") || true
    exit 4
  fi
fi
echo "Verifique ahora el inicio de sesion en la aplicacion (la API tarda unos segundos en arrancar)."
