# Respaldo y restauración (HU-50, HU-51)

Objetivos de diseño: pérdida máxima de datos (RPO) de 24 horas y tiempo de recuperación (RTO) de
4 horas. El RPO se sigue de la frecuencia del respaldo (uno por día) y se sostuvo con cuatro
ejecuciones programadas consecutivas (sección 1). La restauración se probó (HU-51, Finalizada el
08/11/2026) con el procedimiento de la sección 3; los documentos no publican tiempos de
restauración, por lo que el RTO de 4 h es un objetivo sin medición formal.

## 1. Respaldo automático en Azure

El workflow `.github/workflows/respaldo-diario.yml` corre todos los días a las **02:30**
(hora de El Salvador; en el cron es `30 8 * * *` porque GitHub usa UTC y El Salvador está en
UTC−6 todo el año) en un runner de GitHub, fuera del servidor de producción. También se lanza a
mano desde Actions → **Respaldo diario** → *Run workflow*.

1. `pg_dump -Fc` de la base completa, con el cliente de PostgreSQL 18 (el workflow lo instala; la
   base de Azure es PostgreSQL 18).
2. Verifica que el archivo se pueda leer (`pg_restore --list`).
3. Lo sube al contenedor `respaldos` de Azure Blob Storage:
   - `diario/sigpan-AAAA-MM-DD.dump` todos los días,
   - `semanal/...` los domingos,
   - `mensual/...` el día 1.
4. Rotación (`scripts/respaldo/rotar.sh`): borra los diarios de más de 7 días, los semanales de
   más de 28 y los mensuales de más de 365. Quedan 7 diarios, 4 semanales y 12 mensuales.
5. Si algo falla, el paso **Alerta de fallo** abre un issue en el repositorio; GitHub avisa por
   correo a quienes siguen el repositorio.

### Ejecuciones registradas en GitHub Actions

- **Programadas.** El planificador de GitHub inició las ejecuciones con retraso respecto del cron
  de las 02:30: las del 05, 06, 07 y 08/11/2026 comenzaron entre las 08:59 y las 10:38 (hora de
  El Salvador) y terminaron bien. Por eso el RPO de 24 h se respalda con esas cuatro ejecuciones
  consecutivas y no con la hora exacta de las 02:30.
- **Manuales.** El archivo `sigpan-2026-11-04.dump` (264.06 KiB) salió de una ejecución manual el
  04/11/2026 a las 22:56 (hora de El Salvador). Una ejecución manual anterior del 04/11 (19:09)
  falló porque el cliente de PostgreSQL no coincidía con la versión de la base; se corrigió con el
  cambio al cliente 18 (commit `72d9044`).

### Configuración (una sola vez)

En GitHub → Settings → Secrets and variables → Actions, crear:

| Secreto | Valor |
|---|---|
| `DB_HOST` | host de la base de producción |
| `DB_NAME` | nombre de la base |
| `DB_USER` | usuario con permiso de lectura de todo el esquema |
| `DB_PASSWORD` | contraseña |
| `AZURE_STORAGE_CONNECTION_STRING` | cadena de la cuenta de almacenamiento donde se guardan los respaldos |

La base en Azure debe aceptar conexiones de los servicios de Azure (regla de firewall
`0.0.0.0`, la que crea `--public-access 0.0.0.0`), que es desde donde corren los runners de
GitHub. Esa regla permite a **cualquier** servicio de Azure intentar conectarse: la base se
protege con la contraseña y TLS (`DB_SSLMODE=require`), no con la red.

Limitaciones del respaldo: los archivos no se cifran con una clave propia del equipo y el
respaldo y la base comparten la suscripción de Azure; la pérdida de la suscripción perdería
ambos.

## 2. Respaldo local con Docker (sin Azure)

Para la instalación del paquete `sigpan-completo` (volumen `sigpan_datos`), desde la carpeta del
`docker-compose.yml` y con el sistema levantado:

```bash
./backend/scripts/respaldo/respaldo-local.sh
```

Genera `respaldos-locales/sigpan-AAAA-MM-DD-HHMMSS.dump` (formato `pg_dump -Fc`) y
`sigpan-….dump.totales.txt`, con los totales de control del momento del respaldo; verifica que el
archivo se pueda leer y conserva los 7 respaldos más recientes (`CONSERVAR=14` cambia la cifra).
Sin el script, el equivalente manual es:

```bash
docker compose exec postgres pg_dump -U panaderia -d panaderia -Fc --no-owner -f /tmp/sigpan.dump
docker compose cp postgres:/tmp/sigpan.dump ./sigpan.dump
```

(no se usa `> archivo`: en PowerShell esa redirección corrompe un archivo binario).
Copie la carpeta `respaldos-locales/` fuera del equipo: un respaldo en el mismo disco no protege
de la pérdida del disco.

## 3. Restauración paso a paso en Azure (base nueva)

Requiere `psql` y `pg_restore` de PostgreSQL 18 (la misma versión de cliente con que el workflow
genera los respaldos; un `pg_restore` más antiguo no lee el archivo) y `az`, en Linux.

1. **Elegir el respaldo.**
   ```bash
   az storage blob list -c respaldos --prefix diario/ --query "[].name" -o tsv
   ```
2. **Descargarlo.**
   ```bash
   az storage blob download -c respaldos -n diario/sigpan-AAAA-MM-DD.dump -f sigpan.dump
   pg_restore --list sigpan.dump > /dev/null && echo "archivo legible"
   ```
3. **Restaurar en una base nueva** (nunca sobre producción). Defina la base destino y la fecha
   del último día completo anterior al respaldo:
   ```bash
   export DESTINO_HOST=... DESTINO_USER=... DESTINO_PASSWORD=... DESTINO_DB=sigpan_restaurada
   ./scripts/respaldo/restaurar.sh sigpan.dump AAAA-MM-DD
   ```
   El script pide escribir el nombre de la base antes de eliminarla (`DROP DATABASE`) y se
   niega si `DESTINO_HOST`/`DESTINO_DB` coinciden con `DB_HOST`/`DB_NAME` (la base de origen),
   salvo que se defina `PERMITIR_PRODUCCION=SI`. Para uso sin teclado:
   `RESTAURAR_CONFIRMADO=sigpan_restaurada`. Al final imprime los totales de control.
4. **Totales de control del origen**, con la misma consulta y el mismo día:
   ```bash
   psql "host=$DB_HOST dbname=$DB_NAME user=$DB_USER sslmode=require" \
        -v dia=AAAA-MM-DD -f scripts/respaldo/totales-control.sql
   ```
5. **Arrancar la API contra la base restaurada** en otro puerto, sin tocar producción:
   ```bash
   SERVER_PORT=8081 DB_HOST=$DESTINO_HOST DB_NAME=sigpan_restaurada DB_USER=$DESTINO_USER \
   DB_PASSWORD=$DESTINO_PASSWORD DB_SSLMODE=require JWT_SECRETO=<secreto de prueba de 32 o más> \
   AZURE_EMAIL_HABILITADO=false ./mvnw spring-boot:run
   ```
   Con `JPA_DDL_AUTO=validate` (el valor por defecto) la API solo arranca si el esquema
   restaurado coincide con las entidades.
6. **Probar el inicio de sesión** contra esa API con una cuenta que exista en el respaldo:
   ```bash
   curl -s -X POST http://localhost:8081/usuarios/login -H 'Content-Type: application/json' \
        -d '{"email":"<correo>","password":"<clave>"}'
   ```
   La respuesta debe traer `tokenAcceso`.

### Criterio de éxito

La restauración se da por buena solo si se cumplen los cuatro criterios.

| # | Criterio | Cómo se comprueba | Resultado esperado |
|---|---|---|---|
| 1 | El archivo es legible | `pg_restore --list` | Sale sin error |
| 2 | La restauración termina | `restaurar.sh` | Código de salida 0 (usa `--exit-on-error`) |
| 3 | Los totales de control coinciden | `totales-control.sql` en origen y destino | Las 11 filas iguales; `migraciones aplicadas` = 41 y `migracion flyway` = 44 en una base creada desde cero |
| 4 | El servicio arranca y autentica | API en el puerto 8081 y `POST /usuarios/login` | La API arranca sin error de Flyway ni de validación de esquema; el login devuelve `tokenAcceso` |

Si hubo actividad en producción después del respaldo, solo deben coincidir las filas del día
indicado y las acumuladas hasta ese día; las demás pueden diferir por las ventas posteriores.

### Recuperación de producción (solo si se perdió la base)

Primero se restaura en una base nueva y se superan los cuatro criterios. Después, deliberadamente:
detener la Web App de la API, apuntar `DB_NAME` al servidor y la base restaurados (o restaurar con
`PERMITIR_PRODUCCION=SI` sobre la base de producción, aceptando el borrado), volver a iniciar la
Web App y comprobar el inicio de sesión en https://sigpan.student-ues.me.

## 4. Restauración local con Docker

Desde la carpeta del `docker-compose.yml`, con el sistema levantado:

```bash
./backend/scripts/respaldo/restauracion-local.sh respaldos-locales/sigpan-AAAA-MM-DD-HHMMSS.dump
```

Reemplaza **toda** la base local por el respaldo. Orden de las operaciones:

1. **Valida el archivo** con `pg_restore --list` antes de tocar nada. Si no es un respaldo legible,
   termina con código 5 y deja la base y la API como estaban.
2. Pide escribir el nombre de la base.
3. Hace un **respaldo previo automático** en `respaldos-locales/previos/`.
4. Detiene la API, recrea la base y restaura. Si la restauración falla a mitad, intenta volver al
   respaldo previo y termina con código 6.
5. Compara los totales de control con los guardados al respaldar («RESULTADO: los totales de
   control coinciden con los del respaldo.», o las diferencias y código 4).

La API se vuelve a iniciar en cualquier salida del script (éxito, error o Ctrl+C) si el script la
detuvo. Comprobado el 08/11/2026 con un volcado corrupto (código 5, sin cambios en la base ni en
la API), con un volcado con datos dañados (también detectado por `pg_restore --list`), con un
volcado legible que falla al restaurar (recuperó el estado anterior, código 6) y con un respaldo
bueno (totales iguales, código 0). Compruebe después el inicio de sesión en http://localhost:4200.

## Registro de pruebas de restauración

| Fecha | Respaldo usado | Resultado | Duración | Totales de control |
|---|---|---|---|---|
| 08/11/2026 | `diario/sigpan-2026-11-04.dump` (264.06 KiB) | Completada | No medida | No registrados |

La restauración del 08/11/2026 se hizo con el respaldo del 04/11/2026 y se cerró en Jira como
HU-51 (Finalizada el 08/11/2026 a las 08:02). No se anotaron la duración ni los totales de
control, por eso esas celdas dicen «no medida» y «no registrados». La captura del contenedor
`respaldos/diario` de Azure Blob Storage (archivo `sigpan-2026-11-04.dump`, 264.06 KiB, modificado
el 04/11/2026 a las 22:57:11) demuestra que el archivo existía, su tamaño y su fecha; no demuestra
la restauración. Las pruebas siguientes deben llenar todas las celdas: cada una agrega una fila y,
con la duración, permite medir el RTO.
