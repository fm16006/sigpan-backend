# SIGPAN · Backend

API REST del Sistema Integral de Gestión de Panadería en Línea.

**IGF115 · Ingeniería del Software · Ciclo II 2026 · Universidad de El Salvador · Equipo 3**

## Stack

| Capa | Tecnología |
|---|---|
| Lenguaje | Java 21 |
| Framework | Spring Boot 3.5 |
| Base de datos | PostgreSQL 16+ |
| Persistencia | Spring Data JPA |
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

Para una base de pruebas con Docker (puerto 5433):

```bash
docker compose -f docker-compose.dev.yml up -d
```

Al arrancar, `RolSeeder` crea los roles `ADMIN`, `CAJERO`, `PRODUCCION` y `CLIENTE` si no
existen.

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
| Ventas | `/ventas`, `/ventas-detalle`, `/pedido-estados` |
| Usuarios | `/usuarios`, `/roles`, `/auth/registro`, `/auth/verificar`, `/auth/reenviar` |

El detalle de cada endpoint está en Swagger UI.

### Registro de clientes

1. `POST /auth/registro` crea el usuario inactivo y envía un enlace de confirmación.
2. `GET /auth/verificar?token=` activa la cuenta y redirige a `APP_URL_FRONTEND`.
3. `POST /auth/reenviar` genera un enlace nuevo e invalida el anterior.

Las contraseñas se guardan con BCrypt y el token se almacena como hash.

### Imágenes de producto

`POST /productos/{id}/imagen` (multipart, campo `archivo`) sube o reemplaza la imagen;
`DELETE` la elimina. Se aceptan JPEG, PNG y WEBP, validados por contenido.

## Pruebas

```bash
./mvnw test
```

`PanaderiaApplicationTests` levanta el contexto completo y necesita una base disponible.

## Despliegue

Cada push a `deploy/azure-dev` ejecuta las pruebas y publica en Azure App Service
(`.github/workflows/deploy-azure-dev.yml`). La creación de los recursos y la configuración
están en [`docs/despliegue-azure.md`](docs/despliegue-azure.md).

## Pendiente

- Autenticación con Spring Security y JWT; el login debe rechazar usuarios inactivos.
- Restringir la gestión de imágenes al rol `ADMIN`.
- Migraciones con Flyway.
- Reportes.
