# Respaldo y restauración (HU-50, HU-51)

## Respaldo automático

El workflow `.github/workflows/respaldo-diario.yml` corre todos los días a las **2:30 a. m.**
(hora de El Salvador; en el cron es `30 8 * * *` porque GitHub usa UTC) en un runner de GitHub,
fuera del servidor de producción.

1. `pg_dump -Fc` de la base completa.
2. Verifica que el archivo se pueda leer (`pg_restore --list`).
3. Lo sube al contenedor `respaldos` de Azure Blob Storage:
   - `diario/sigpan-AAAA-MM-DD.dump` todos los días,
   - `semanal/...` los domingos,
   - `mensual/...` el día 1.
4. Rotación (`scripts/respaldo/rotar.sh`): borra los diarios de más de 7 días, los semanales de
   más de 28 y los mensuales de más de 365. Quedan 7 diarios, 4 semanales y 12 mensuales.
5. Si algo falla, el paso **Alerta de fallo** abre un issue en el repositorio; GitHub avisa por
   correo al equipo (y al autor del último cambio, por la falla del workflow).

### Configuración (una sola vez)

En GitHub → Settings → Secrets and variables → Actions, crear:

| Secreto | Valor |
|---|---|
| `DB_HOST` | host de la base de producción |
| `DB_NAME` | nombre de la base |
| `DB_USER` | usuario con permiso de lectura de todo el esquema |
| `DB_PASSWORD` | contraseña |
| `AZURE_STORAGE_CONNECTION_STRING` | cadena de la cuenta de almacenamiento donde se guardan los respaldos |

La base en Azure debe aceptar conexiones de los servicios de Azure (regla `0.0.0.0` del
firewall), que es desde donde corren los runners de GitHub.

Para probarlo sin esperar a la noche: Actions → **Respaldo diario** → *Run workflow*.

## Restauración paso a paso

Requiere `psql`, `pg_restore` (PostgreSQL 18, la versión de la base en Azure) y `az`, en Linux.

1. **Elegir el respaldo.** Listar los disponibles:
   ```bash
   az storage blob list -c respaldos --prefix diario/ --query "[].name" -o tsv
   ```
2. **Descargarlo:**
   ```bash
   az storage blob download -c respaldos -n diario/sigpan-2026-10-29.dump -f sigpan.dump
   ```
3. **Restaurar en una base limpia** (nunca sobre producción directamente):
   ```bash
   export DESTINO_HOST=... DESTINO_USER=... DESTINO_PASSWORD=... DESTINO_DB=sigpan_restaurada
   ./scripts/respaldo/restaurar.sh sigpan.dump 2026-10-28
   ```
   El script borra y crea `DESTINO_DB`, restaura y al final imprime los totales de control del
   día indicado (el último día completo antes del respaldo).
4. **Comparar con producción** los mismos totales:
   ```bash
   psql "host=$DB_HOST dbname=$DB_NAME user=$DB_USER sslmode=require" \
        -v dia=2026-10-28 -f scripts/respaldo/totales-control.sql
   ```
   Los conteos de ventas, total vendido, movimientos, existencias, usuarios, bitácora y la
   versión de Flyway deben coincidir (si hubo actividad después del respaldo, solo los del día
   indicado y anteriores).
5. **Pasar a producción**, solo si se perdió la base: detener la Web App, restaurar con el mismo
   script apuntando al servidor de producción y a la base que usa la app, y volver a iniciarla.
   Flyway valida el esquema al arrancar.

## Registro de pruebas de restauración

| Fecha | Respaldo usado | Base destino | Totales coinciden | Responsable |
|---|---|---|---|---|
| | | | | |
