#!/usr/bin/env bash
# Borra los respaldos fuera de la retencion: diario 7 dias, semanal 28 dias, mensual 365 dias.
set -euo pipefail

CONTENEDOR="${RESPALDO_CONTENEDOR:-respaldos}"
HOY="${1:-$(TZ=America/El_Salvador date +%F)}"

limpiar() {
  local carpeta="$1" dias="$2" limite
  limite=$(date -d "$HOY - $dias days" +%F)
  az storage blob list -c "$CONTENEDOR" --prefix "$carpeta/" --query "[].name" -o tsv --only-show-errors |
    while read -r nombre; do
      fecha=$(echo "$nombre" | grep -oE '[0-9]{4}-[0-9]{2}-[0-9]{2}' || true)
      if [ -n "$fecha" ] && [[ "$fecha" < "$limite" ]]; then
        az storage blob delete -c "$CONTENEDOR" -n "$nombre" --only-show-errors
        echo "borrado $nombre"
      fi
    done
}

limpiar diario 7
limpiar semanal 28
limpiar mensual 365
