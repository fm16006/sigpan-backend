# Despliegue en Azure (API y web)

SIGPAN corre en dos Azure App Service Linux (web y API), más una base PostgreSQL y una cuenta
de almacenamiento:

| Pieza | Recurso | Dirección |
|---|---|---|
| Web (Angular con SSR y Express, Node 24) | Web App `frontend-sigpan-igf115` | https://sigpan.student-ues.me |
| API (Spring Boot, Java 21) | Web App `api-sigpan-igf115` | https://api.student-ues.me |
| Base de datos | Azure Database for PostgreSQL, servidor flexible (nivel Burstable, `Standard_B1ms`), PostgreSQL 18 | — |
| Imágenes y respaldos | Cuenta de almacenamiento `stsigpanigf115`: contenedores `panaderia` (imágenes de producto) y `respaldos` | — |
| Correo | Azure Communication Services (remitente `DoNotReply@student-ues.me`) | — |

PostgreSQL 18 consta en el flujo `respaldo-diario.yml` («la base de Azure es 18»); se confirma con
`az postgres flexible-server show -g $RG -n $DB_SERVER --query version -o tsv`. En local, en las
pruebas de CI y en Docker Compose se usa PostgreSQL 17.

**Ramas.** La rama de referencia de producción es `main`. El repositorio conserva el despliegue
disparado por `push` a `deploy/azure-dev`; el workflow de respaldo corre sobre `main`. La rama
`dev` integra el trabajo y no despliega.

| Workflow | Repositorio | Disparador | Qué hace |
|---|---|---|---|
| `pruebas.yml` | sigpan-backend | `push` a cualquier rama menos `deploy/azure-dev`, y `pull_request` | `./mvnw -B test` contra PostgreSQL 17 de servicio y cobertura JaCoCo como artefacto |
| `deploy-azure-dev.yml` | sigpan-backend | `push` a `deploy/azure-dev` y manual | Pruebas, `./mvnw -B package -DskipTests`, publicación del `.jar` en `api-sigpan-igf115` y prueba de humo con `curl` a la raíz de la API |
| `deploy-azure-dev.yml` | sigpan-frontend | `push` a `deploy/azure-dev` y manual | `npm ci`, `npx ng test --watch=false`, `npm run build` (SSR), publicación de `dist/proyecto-panaderia-igf115` en `frontend-sigpan-igf115` |
| `respaldo-diario.yml` | sigpan-backend | todos los días a las 02:30 (El Salvador) y manual | `pg_dump`, verificación, carga a Blob y rotación (ver `respaldo-y-restauracion.md`) |

El repositorio de la web no tiene un workflow de pruebas para `pull_request`: sus pruebas corren
dentro del workflow de despliegue. El entorno de GitHub de los dos `deploy-azure-dev.yml` se llama
`azure-dev`. Los pasos siguientes se hacen **una sola vez**; después basta con hacer `push` a
`deploy/azure-dev`.

---

## 1. Variables

```bash
RG=rg-sigpan
LOC=<ubicación>                 # la que permita la suscripción, ver abajo
APP=api-sigpan-igf115           # nombre global en *.azurewebsites.net (API)
APP_WEB=frontend-sigpan-igf115  # nombre global en *.azurewebsites.net (web)
PLAN=plan-sigpan
DB_SERVER=sigpan-db-dev         # nombre global en *.postgres.database.azure.com
DB_ADMIN=sigpanadmin
DB_PASSWORD='...'               # una contraseña nueva, larga; guardarla fuera de git
```

Las suscripciones de estudiante suelen tener permitidas solo algunas ubicaciones. Lo seguro es usar
la misma de la cuenta de almacenamiento que ya funciona:

```bash
az storage account show -n stsigpanigf115 --query location -o tsv
```

Si `APP`, `APP_WEB` o `DB_SERVER` ya están tomados, se cambian aquí y en el workflow
correspondiente (`AZURE_WEBAPP_NAME`).

## 2. Base de datos

```bash
az group create -n $RG -l $LOC

az postgres flexible-server create \
  -g $RG -n $DB_SERVER -l $LOC \
  --tier Burstable --sku-name Standard_B1ms --storage-size 32 \
  --version 18 \
  --admin-user $DB_ADMIN --admin-password "$DB_PASSWORD" \
  --database-name panaderia \
  --public-access 0.0.0.0
```

`--public-access 0.0.0.0` agrega la regla de firewall que deja entrar a los servicios de Azure,
el App Service y los runners de GitHub del respaldo incluidos. Para conectarse desde un equipo,
por ejemplo con DBeaver, hay que agregar su IP:

```bash
az postgres flexible-server firewall-rule create \
  -g $RG -n $DB_SERVER --rule-name mi-ip --start-ip-address <ip> --end-ip-address <ip>
```

El esquema lo crea Flyway al arrancar la API y `RolSeeder` inserta los roles. Los respaldos se
generan con el cliente de PostgreSQL 18; para restaurarlos hace falta `pg_restore` 18.

## 3. App Services

```bash
# Un solo plan B1 puede alojar las dos apps
az appservice plan create -g $RG -n $PLAN -l $LOC --is-linux --sku B1

# API: Java 21
az webapp create -g $RG -p $PLAN -n $APP --runtime "JAVA:21-java21"
az webapp config set -g $RG -n $APP --always-on true

# Web: Node 24 (confirmar el texto exacto con: az webapp list-runtimes --os linux)
az webapp create -g $RG -p $PLAN -n $APP_WEB --runtime "NODE:24-lts"
az webapp config set -g $RG -n $APP_WEB --always-on true
```

Se usa B1 y no F1: el plan gratuito limita la CPU a 60 minutos por día y apaga la app, y
Spring Boot tarda en arrancar (la primera cotización tras un período de inactividad tardó 3.95 s por el arranque en frío de la JVM). La web
no necesita *Application settings*: la dirección de la API va compilada en el cliente
(`src/environments/environment.ts`, `https://api.student-ues.me`). El workflow agrega un
`package.json` con `"start": "node server/server.mjs"`, que es lo que App Service ejecuta.

## 4. Configuración de la API

Son las mismas variables del `.env` (tabla en el manual técnico), ahora como *Application
settings*. **No se define `SERVER_PORT`**: App Service lo inyecta solo y la app ya lo lee.

```bash
az webapp config appsettings set -g $RG -n $APP --settings \
  DB_HOST="$DB_SERVER.postgres.database.azure.com" \
  DB_PORT=5432 \
  DB_NAME=panaderia \
  DB_SSLMODE=require \
  DB_USER="$DB_ADMIN" \
  DB_PASSWORD="$DB_PASSWORD" \
  DB_SCHEMA=public \
  JPA_DDL_AUTO=validate \
  APP_URL_PUBLICA="https://api.student-ues.me" \
  APP_URL_FRONTEND="https://sigpan.student-ues.me" \
  AZURE_EMAIL_CONNECTION_STRING="<cadena de Communication Services>" \
  AZURE_EMAIL_REMITENTE="DoNotReply@student-ues.me" \
  AZURE_EMAIL_HABILITADO=<true o false> \
  AZURE_STORAGE_CONNECTION_STRING="<cadena de la cuenta stsigpanigf115>" \
  AZURE_STORAGE_CONTENEDOR=panaderia \
  JWT_SECRETO="$(openssl rand -base64 48)" \
  CORS_ORIGENES="https://sigpan.student-ues.me" \
  COOKIE_SAME_SITE=None \
  COOKIE_SEGURA=true \
  GOOGLE_CLIENT_ID="<ID de cliente de Google, público>"
```

- `AZURE_STORAGE_CONTENEDOR=panaderia`: es el contenedor de producción. El valor por defecto del
  código (`imagenes`) solo aplica a una instalación nueva en la que se cree ese contenedor.
- `AZURE_EMAIL_HABILITADO`: con `true` se envían correos reales por Communication Services; con
  `false` el correo se escribe en el log (`az webapp log tail -g $RG -n $APP`). Sin la cadena de
  conexión, `true` no puede enviar.
- `COOKIE_SAME_SITE=None` con `COOKIE_SEGURA=true` es el par para HTTPS con web y API en
  dominios distintos; en localhost se usan `Lax` y `false` (ver `.env.ejemplo`).
- `JWT_SECRETO` es distinto en cada ambiente y no se versiona.
- La aplicación fija la zona `America/El_Salvador` al arrancar, aunque el servidor corra en UTC.

## 5. Dominios

Los dominios `sigpan.student-ues.me` (web) y `api.student-ues.me` (API) apuntan a las Web Apps
con un registro CNAME hacia `<app>.azurewebsites.net` y un registro TXT `asuid.<subdominio>`
con el identificador de verificación del App Service. Para repetirlo:

```bash
az webapp config hostname add -g $RG --webapp-name $APP --hostname api.student-ues.me
az webapp config ssl create -g $RG -n $APP --hostname api.student-ues.me
az webapp config ssl bind -g $RG -n $APP --certificate-thumbprint <huella> --ssl-type SNI
```

(lo mismo con `$APP_WEB` y `sigpan.student-ues.me`).

## 6. Conectar GitHub

Cada workflow se autentica con el *publish profile* de su Web App. Las Web Apps nuevas traen
desactivada la autenticación básica que ese perfil necesita, así que primero se activa:

```bash
for A in $APP $APP_WEB; do
  az resource update -g $RG --namespace Microsoft.Web --resource-type basicPublishingCredentialsPolicies \
    --parent sites/$A --name scm --set properties.allow=true
done

az webapp deployment list-publishing-profiles -g $RG -n $APP --xml > perfil-api.xml
az webapp deployment list-publishing-profiles -g $RG -n $APP_WEB --xml > perfil-web.xml
```

En GitHub, **Settings → Secrets and variables → Actions → New repository secret**:

| Repositorio | Secreto | Valor |
|---|---|---|
| sigpan-backend | `AZURE_WEBAPP_PUBLISH_PROFILE` | contenido completo de `perfil-api.xml` |
| sigpan-frontend | `AZURE_WEBAPP_PUBLISH_PROFILE` | contenido completo de `perfil-web.xml` |
| sigpan-backend | `DB_HOST`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | datos de la base de producción (respaldo) |
| sigpan-backend | `AZURE_STORAGE_CONNECTION_STRING` | cadena de `stsigpanigf115` (respaldo) |

Hace falta permiso de administrador en cada repositorio. Después, **borrar los dos `.xml`**:
contienen credenciales de despliegue.

## 7. Comprobar

`push` a `deploy/azure-dev` (o **Actions → Despliegue Azure (dev) → Run workflow**). Al terminar:

```bash
curl -I https://api.student-ues.me/swagger-ui.html
curl -I https://sigpan.student-ues.me/
az webapp log tail -g $RG -n $APP    # si algo falla al arrancar
```

La API publica Swagger UI y la web responde 200. Si el despliegue de la API falla en la prueba
de humo, el log de arranque muestra el error de Flyway o de conexión.

## Al terminar el proyecto

```bash
az group delete -n $RG
```

Y rotar las claves de Communication Services y de Storage.
