# SIGPAN · Backend

API REST del Sistema Integral de Gestión de Panadería en Línea.

**IGF115 · Ingeniería del Software · Ciclo II 2026 · Universidad de El Salvador · Equipo 3**

## Stack

| Capa | Tecnología |
|---|---|
| Lenguaje | Java 21 |
| Framework | Spring Boot 3.5 |
| Base de datos | PostgreSQL 17 |
| Persistencia | Spring Data JPA y Flyway |
| Documentación de API | springdoc-openapi (Swagger UI) |
| Correo | Azure Communication Services |
| Imágenes | Azure Blob Storage |
| Despliegue | Azure App Service + GitHub Actions |

## Requisitos

- JDK 21
- Maven 3.9+ o el wrapper incluido (`./mvnw`)
- PostgreSQL, local o con `docker-compose.dev.yml`

## Puesta en marcha

```bash
cp .env.ejemplo .env      # rellenar los valores
./mvnw spring-boot:run
```

| Servicio | URL |
|---|---|
| API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Esquema OpenAPI | http://localhost:8080/v3/api-docs |

Para levantar la base, la API y el frontend (`http://localhost:4200`, requiere `../sigpan-frontend`) con un solo comando:

```bash
POSTGRES_PASSWORD=... JWT_SECRETO=... docker compose up -d --build
```

Solo la base local, con Docker (puerto 5432):

```bash
docker compose -f docker-compose.dev.yml up -d
```

Al arrancar, Flyway aplica las migraciones y `RolSeeder` crea los roles que falten.

## Variables de entorno

Se leen del archivo `.env`, que no se versiona. Una variable del sistema tiene prioridad
sobre el archivo.

| Variable | Uso |
|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | Ubicación de PostgreSQL |
| `DB_USER`, `DB_PASSWORD` | Credenciales de la base |
| `DB_SSLMODE` | `require` en Azure, `disable` o `prefer` en local |
| `DB_SCHEMA`, `JPA_DDL_AUTO`, `JPA_SHOW_SQL` | Esquema y comportamiento de Hibernate |
| `APP_URL_PUBLICA` | URL de esta API; se usa en el enlace del correo |
| `APP_URL_FRONTEND` | A dónde se redirige tras confirmar la cuenta |
| `AZURE_EMAIL_CONNECTION_STRING`, `AZURE_EMAIL_REMITENTE` | Envío de correos |
| `AZURE_EMAIL_HABILITADO` | En `false` el correo se escribe en el log en vez de enviarse |
| `AZURE_STORAGE_CONNECTION_STRING`, `AZURE_STORAGE_CONTENEDOR` | Almacenamiento de imágenes |
| `APP_ROL_POR_DEFECTO`, `APP_HORAS_VIGENCIA_TOKEN` | Rol y vigencia del enlace de registro |
| `JWT_SECRETO` | Firma de los tokens; mínimo 32 caracteres, distinto en cada ambiente |
| `JWT_MINUTOS`, `REFRESCO_DIAS` | Vigencia del token de acceso (15, menor que la inactividad de 30) y de la sesión (7) |
| `CORS_ORIGENES` | Orígenes del frontend permitidos, separados por coma |
| `COOKIE_SAME_SITE`, `COOKIE_SEGURA` | Atributos de la cookie de sesión (`None` y `true` por defecto) |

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
POSTGRES_PASSWORD=... JWT_SECRETO=... docker compose --profile pruebas run --rm pruebas
```

El informe queda en `target/docker/site/jacoco/index.html`.

Las pruebas no leen el `.env`: las de integración usan la base indicada en las variables y fallan
si no se indica. Solo unitarias: `./mvnw test '-Dtest=!PanaderiaApplicationTests,!*IntegracionTest'
-Dsurefire.failIfNoSpecifiedTests=false`. El informe de cobertura queda en `target/site/jacoco`.

## Despliegue

Cada push a `deploy/azure-dev` ejecuta las pruebas y publica en Azure App Service
(`.github/workflows/deploy-azure-dev.yml`). La creación de los recursos y la configuración
están en [`docs/despliegue-azure.md`](docs/despliegue-azure.md).

