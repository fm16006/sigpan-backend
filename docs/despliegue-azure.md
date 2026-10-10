# Despliegue en Azure App Service

La rama `deploy/azure-dev` se publica sola: cada push corre las pruebas, empaqueta el jar y
lo sube a la Web App `api-sigpan-igf115`. El workflow está en
`.github/workflows/deploy-azure-dev.yml`.

Esto se hace **una sola vez**. Después basta con hacer push.

---

## 1. Variables

```bash
RG=rg-sigpan
LOC=eastus2                     # ver nota abajo
APP=api-sigpan-igf115              # nombre global en *.azurewebsites.net
PLAN=plan-sigpan
DB_SERVER=sigpan-db-dev         # nombre global en *.postgres.database.azure.com
DB_ADMIN=sigpanadmin
DB_PASSWORD='...'               # una contraseña nueva, larga; guardarla fuera de git
```

Las suscripciones de estudiante suelen tener permitidas solo algunas regiones. Lo seguro es
usar la misma que la cuenta de almacenamiento que ya funciona:

```bash
az storage account show -n alumnifiarepository --query location -o tsv
```

Si `APP` o `DB_SERVER` ya están tomados, se cambian aquí, y `APP` también en el workflow
(`AZURE_WEBAPP_NAME`).

## 2. Base de datos

El App Service no alcanza la base de `alumni-server`, que está en una red privada. Se crea
una en Azure:

```bash
az group create -n $RG -l $LOC

az postgres flexible-server create \
  -g $RG -n $DB_SERVER -l $LOC \
  --tier Burstable --sku-name Standard_B1ms --storage-size 32 \
  --version 16 \
  --admin-user $DB_ADMIN --admin-password "$DB_PASSWORD" \
  --database-name panaderia \
  --public-access 0.0.0.0
```

`--public-access 0.0.0.0` agrega la regla de firewall que deja entrar a los servicios de
Azure, el App Service incluido. Para conectarse desde tu máquina, por ejemplo con DBeaver,
hay que agregar tu IP:

```bash
az postgres flexible-server firewall-rule create \
  -g $RG -n $DB_SERVER --rule-name mi-ip --start-ip-address <tu-ip> --end-ip-address <tu-ip>
```

El esquema lo crea Hibernate al arrancar (`JPA_DDL_AUTO=update`), y `RolSeeder` inserta
los roles.

## 3. App Service

```bash
az appservice plan create -g $RG -n $PLAN -l $LOC --is-linux --sku B1

az webapp create -g $RG -p $PLAN -n $APP --runtime "JAVA:21-java21"

az webapp config set -g $RG -n $APP --always-on true
```

Se usa B1 y no F1: el plan gratuito limita la CPU a 60 minutos por día y apaga la app, y
Spring Boot tarda en arrancar.

## 4. Configuración de la app

Son las mismas variables del `.env`, ahora como Application settings. **No se define
`SERVER_PORT`**: App Service lo inyecta solo y la app ya lo lee.

```bash
az webapp config appsettings set -g $RG -n $APP --settings \
  DB_HOST="$DB_SERVER.postgres.database.azure.com" \
  DB_PORT=5432 \
  DB_NAME=panaderia \
  DB_SSLMODE=require \
  DB_USER="$DB_ADMIN" \
  DB_PASSWORD="$DB_PASSWORD" \
  DB_SCHEMA=public \
  JPA_DDL_AUTO=update \
  APP_URL_PUBLICA="https://$APP.azurewebsites.net" \
  APP_URL_FRONTEND="http://localhost:4200" \
  AZURE_EMAIL_CONNECTION_STRING="<la del .env>" \
  AZURE_EMAIL_REMITENTE="DoNotReply@student-ues.me" \
  AZURE_EMAIL_HABILITADO=false \
  AZURE_STORAGE_CONNECTION_STRING="<la del .env>" \
  AZURE_STORAGE_CONTENEDOR=imagenes \
  JWT_SECRETO="$(openssl rand -base64 48)" \
  CORS_ORIGENES="https://student-ues.me,http://localhost:4200" \
  COOKIE_SAME_SITE=None \
  COOKIE_SEGURA=true
```

`AZURE_EMAIL_HABILITADO=false` es intencional: mientras no haya autenticación, cualquiera
podría usar `/auth/registro` para mandar correos desde el dominio. Con `false` el correo se
escribe en el log (`az webapp log tail -g $RG -n $APP`). Se activa cuando exista login.

Por la misma razón, `/productos/{id}/imagen` queda abierto a subidas de cualquiera.

## 5. Conectar GitHub

El workflow se autentica con el *publish profile* de la Web App. Las Web Apps nuevas traen
desactivada la autenticación básica que ese perfil necesita, así que primero se activa:

```bash
az resource update -g $RG --namespace Microsoft.Web --resource-type basicPublishingCredentialsPolicies \
  --parent sites/$APP --name scm --set properties.allow=true

az webapp deployment list-publishing-profiles -g $RG -n $APP --xml > perfil.xml
```

En GitHub: **fm16006/sigpan-backend → Settings → Secrets and variables → Actions → New
repository secret**:

- Nombre: `AZURE_WEBAPP_PUBLISH_PROFILE`
- Valor: el contenido completo de `perfil.xml`

Hace falta permiso de administrador en el repositorio. Después, **borrar `perfil.xml`**:
contiene credenciales de despliegue.

`gh secret set` no sirve aquí: `gh` está autenticado como `escnil994`, que no tiene acceso
al repositorio.

## 6. Comprobar

Push a `deploy/azure-dev`, o **Actions → Despliegue Azure (dev) → Run workflow**. Al
terminar:

```bash
curl https://$APP.azurewebsites.net/swagger-ui.html -I
az webapp log tail -g $RG -n $APP    # si algo falla al arrancar
```

## Al terminar el proyecto

```bash
az group delete -n $RG
```

Y rotar las claves de Communication Services y de Storage.
