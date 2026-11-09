# SIGPAN · Backend

API REST del Sistema Integral de Gestión de Panadería en Línea.

**IGF115 · Ingeniería del Software · Ciclo II 2026 · Universidad de El Salvador · Equipo 3**

## Stack

| Capa | Tecnología |
|---|---|
| Lenguaje | Java 21 |
| Framework | Spring Boot 3.5 |
| Base de datos | PostgreSQL 17 (local, CI y Compose); PostgreSQL 18 en Azure |
| Persistencia | Spring Data JPA y Flyway |
| Documentación de API | springdoc-openapi (Swagger UI) |
| Correo | Azure Communication Services |
| Imágenes | Azure Blob Storage |
| Despliegue | Azure App Service + GitHub Actions |

## Requisitos

- JDK 21 (Eclipse Temurin)
- Maven 3.9+ o el wrapper incluido (`./mvnw`; descarga Maven 3.9.16)
- Docker (con Compose v2) para la base: PostgreSQL 17 en `docker-compose.dev.yml`, o un PostgreSQL 17 instalado

## Puesta en marcha (desarrollo)

Desde esta carpeta (`backend/` en `Producto Final/sigpan-completo`; `sigpan-backend/` en
`Código Fuente`):

```bash
cp .env.ejemplo .env                                 # en Windows: copy .env.ejemplo .env
docker compose -f docker-compose.dev.yml up -d       # PostgreSQL 17 en 127.0.0.1:5432
./mvnw spring-boot:run                               # en Windows: mvnw.cmd spring-boot:run
```

El `.env.ejemplo` ya trae todo lo necesario para localhost (`POSTGRES_PASSWORD` y `DB_PASSWORD`
iguales, `JWT_SECRETO` de demostración, `JPA_DDL_AUTO=validate`, `JWT_MINUTOS=15`,
`COOKIE_SAME_SITE=Lax` y `COOKIE_SEGURA=false`). Son valores de desarrollo: para un servidor con
HTTPS cambie `COOKIE_SAME_SITE=None` y `COOKIE_SEGURA=true`, defina su propio `JWT_SECRETO`
(`openssl rand -base64 48`), `DB_SSLMODE=require` y las URL y orígenes reales.

| Servicio | URL |
|---|---|
| API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Esquema OpenAPI | http://localhost:8080/v3/api-docs |

Al arrancar, Flyway aplica las migraciones (41 archivos, V1 a V44; faltan V4, V24 y V27) y
`RolSeeder` crea los roles que falten. La base nace sin usuarios. Para cargar las 7 cuentas de
demostración y unos productos (solo en el paquete `sigpan-completo`):

```bash
docker compose -f docker-compose.dev.yml exec -T postgres psql -U panaderia -d panaderia -v ON_ERROR_STOP=1 -f - < ../semilla/semilla.sql
```

Las cuentas usan la clave pública `Pan12345`: solo para desarrollo local.

Para levantar la base, la API y el frontend (`http://localhost:4200`) con Compose desde esta
carpeta hace falta el frontend vecino (`../sigpan-frontend`, o `FRONTEND_DIR=../frontend` en
`sigpan-completo`) y `POSTGRES_PASSWORD` y `JWT_SECRETO` en el `.env`:

```bash
docker compose up -d --build
```

En `sigpan-completo` es más simple usar el `docker-compose.yml` de la carpeta raíz, que además
carga la semilla.

## Variables de entorno

Se leen del archivo `.env`, que no se versiona. Una variable del sistema tiene prioridad
sobre el archivo.

| Variable | Uso |
|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | Ubicación de PostgreSQL |
| `DB_USER`, `DB_PASSWORD` | Credenciales de la base |
| `DB_SSLMODE` | `require` en Azure, `disable` o `prefer` en local |
| `DB_SCHEMA`, `JPA_DDL_AUTO`, `JPA_SHOW_SQL` | Esquema y comportamiento de Hibernate (`validate`: solo comprueba el esquema que crea Flyway) |
| `APP_URL_PUBLICA` | URL de esta API; se usa en el enlace del correo |
| `APP_URL_FRONTEND` | A dónde se redirige tras confirmar la cuenta |
| `AZURE_EMAIL_CONNECTION_STRING`, `AZURE_EMAIL_REMITENTE` | Envío de correos |
| `AZURE_EMAIL_HABILITADO` | En `false` el correo se escribe en el log en vez de enviarse |
| `AZURE_STORAGE_CONNECTION_STRING`, `AZURE_STORAGE_CONTENEDOR` | Almacenamiento de imágenes |
| `APP_ROL_POR_DEFECTO`, `APP_HORAS_VIGENCIA_TOKEN` | Rol y vigencia del enlace de registro |
| `JWT_SECRETO` | Firma de los tokens; mínimo 32 caracteres, distinto en cada ambiente |
| `JWT_MINUTOS`, `REFRESCO_DIAS` | Vigencia del token de acceso (15 minutos, menor que la inactividad de 30) y de la sesión (7 días) |
| `CORS_ORIGENES` | Orígenes del frontend permitidos, separados por coma |
| `COOKIE_SAME_SITE`, `COOKIE_SEGURA` | Atributos de la cookie de sesión. El código usa `None` y `true` (HTTPS con web y API en dominios distintos); `.env.ejemplo` pone `Lax` y `false` para localhost |
| `POSTGRES_PASSWORD`, `POSTGRES_USER`, `POSTGRES_DB` | Solo para Docker Compose: contraseña, usuario y nombre de la base que crea el contenedor (`panaderia`); `DB_PASSWORD` debe coincidir con `POSTGRES_PASSWORD` |

## Estructura

```
src/main/java/ues/edu/sv/panaderia/
├── config/        Configuración, carga del .env, Azure, roles iniciales
├── control/       Controladores REST
├── service/       Lógica de negocio
├── repository/    Repositorios JPA
├── modelo/
│   ├── entity/    Entidades
│   ├── dto/       Request y response
│   └── mapper/    Conversión entre entidades y DTO
└── excepcion/     Excepciones y manejador global
```

## Módulos

| Área | Recursos |
|---|---|
| Catálogo | `/categorias`, `/productos`, `/productos/{id}/imagen`, `/combos` |
| Promociones | `/promociones`, `/promociones-productos` |
| Inventario | `/materias-primas`, `/inventarios`, `/movimientos-inventario` |
| Producción | `/formulas`, `/formula-detalles`, `/producciones`, `/produccion-detalle` |
| Ventas | `/ventas`, `/ventas-detalle`, `/pedido-estados`, `/turnos` |
| Reportes y bitácora | `/reportes`, `/logs` |
| Usuarios | `/usuarios`, `/roles` |

El detalle de cada endpoint está en Swagger UI.

### Usuarios y sesión

| Endpoint | Acceso | Uso |
|---|---|---|
| `POST /usuarios` | público | Sin sesión registra un cliente inactivo y envía el correo de confirmación. Con sesión de `ADMINISTRADOR` permite elegir `rolId` y el usuario queda activo |
| `GET /usuarios/verificar?token=` | público | Activa la cuenta y redirige a `APP_URL_FRONTEND/auth/login?verificado=1` |
| `POST /usuarios/reenviar-verificacion` | público | Genera un enlace nuevo e invalida el anterior |
| `POST /usuarios/login` | público | Devuelve `tokenAcceso` y deja la cookie `refresh_token` |
| `POST /usuarios/renovar-token` | público | Emite un token nuevo con la cookie y la rota |
| `POST /usuarios/logout` | público | Revoca la cookie |
| `GET /usuarios/perfil` | con sesión | Usuario de la sesión actual |

Las peticiones protegidas llevan `Authorization: Bearer <tokenAcceso>`. En Swagger UI se
usa el botón **Authorize**.

### Roles y permisos

| Rol | Acceso |
|---|---|
| `ADMINISTRADOR` | Todo: usuarios y roles, precios, promociones, ventas, producción e inventario |
| `JEFE_PRODUCCION` | Recetas y producción; consulta inventario; edita productos sin cambiar precio |
| `BODEGUERO` | Insumos, inventario y movimientos |
| `CAJERO` | Ventas de mostrador, corte de caja y pedidos en línea |
| `DESPACHADOR` | Pedidos en línea |
| `CLIENTE` | Pedidos propios |
| `AUDITOR` | Solo lectura: bitácora y reportes generales, detallados y sumarizados |

Sin sesión se consulta el catálogo (`GET` de productos, categorías, promociones y combos).
Cualquier ruta que no tenga regla explícita queda reservada al administrador.

### Ventas

| Endpoint | Rol | Uso |
|---|---|---|
| `POST /ventas/pedido` | `CLIENTE` | Pedido en línea con sus líneas, a nombre del usuario de la sesión |
| `GET /ventas/mis-pedidos` | con sesión | Pedidos propios |
| `POST /ventas/mostrador` | `CAJERO` | Venta del punto de venta |
| `POST /ventas/encargo/{clienteId}` | `CAJERO` | Encargo a nombre de un cliente; sale del inventario cuando queda listo |
| `GET /ventas/corte?fecha=` | `CAJERO` | Corte del día; el cajero ve sus ventas y el administrador todas |
| `GET /ventas/pedidos` | `CAJERO`, `DESPACHADOR` | Cola de pedidos en línea |
| `PATCH /ventas/{id}/estado?estado=` | `CAJERO`, `DESPACHADOR` | `PENDIENTE`, `CONFIRMADO`, `EN_PREPARACION`, `LISTO`, `EN_RUTA`, `EN_ESPERA_RETIRO`, `ENTREGADO`, `CANCELADO` |

El precio de cada línea se copia del producto al momento de la venta.

El primer administrador se crea registrándolo normalmente y promoviéndolo en la base:

```sql
update usuarios
set rol_id = (select id from roles where nombre = 'ADMINISTRADOR'), activo = true
where email = 'correo@dominio.com';
```

### Imágenes de producto

`POST /productos/{id}/imagen` (multipart, campo `archivo`) sube o reemplaza la imagen;
`DELETE` la elimina. Se aceptan JPEG, PNG y WEBP, validados por contenido.

## Pruebas

```bash
DB_HOST=localhost DB_NAME=panaderia DB_USER=panaderia DB_PASSWORD=... DB_SSLMODE=disable \
JWT_SECRETO=clave-de-pruebas-con-mas-de-32-caracteres AZURE_EMAIL_HABILITADO=false ./mvnw test
```

Con Docker, sin instalar nada más, todas las pruebas con cobertura contra PostgreSQL 17:

```bash
docker compose --profile pruebas run --rm pruebas
```

(con `POSTGRES_PASSWORD` y `JWT_SECRETO` en el `.env`). El informe queda en
`target/docker/site/jacoco/index.html`.

Las pruebas no leen el `.env`: las de integración usan la base indicada en las variables y fallan
si no se indica. Las de concurrencia (`Concurrencia*IntegracionTest`, `RollbackVentaIntegracionTest`)
ejecutan `SET LOCAL session_replication_role = replica`, por lo que el usuario de la base de
pruebas debe ser superusuario (lo es en el contenedor de `docker-compose.yml` y en el PostgreSQL de
servicio de la CI). Solo unitarias: `./mvnw test '-Dtest=!PanaderiaApplicationTests,!*IntegracionTest'
-Dsurefire.failIfNoSpecifiedTests=false`. El informe de cobertura queda en `target/site/jacoco`.

## Respaldo y restauración

`scripts/respaldo/` trae los scripts de respaldo y restauración (Azure y local con Docker). El
procedimiento, el criterio de éxito y el registro de pruebas están en
[`docs/respaldo-y-restauracion.md`](docs/respaldo-y-restauracion.md).

## Despliegue

La rama de referencia de producción es `main`. El repositorio conserva el despliegue disparado por
`push` a `deploy/azure-dev`: ese `push` ejecuta las pruebas y publica en Azure App Service
(`.github/workflows/deploy-azure-dev.yml`) la API en https://api.student-ues.me; el repositorio de la
web hace lo mismo con el cliente en https://sigpan.student-ues.me. La creación de los recursos y la
configuración están en [`docs/despliegue-azure.md`](docs/despliegue-azure.md).
