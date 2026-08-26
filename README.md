# SIGPAN · Backend

API REST del Sistema Integral de Gestión de Panadería en Línea.

**IGF115 · Ingeniería del Software · Ciclo II 2026 · Universidad de El Salvador · Equipo 3**

---

## Estado

Repositorio vacío. La primera línea de código se escribe el **21 de septiembre de 2026**, con
el arranque del Sprint 2. Este README describe cómo va a quedar el repositorio y qué reglas lo
gobiernan, no lo que ya existe.

## Stack

| Capa | Tecnología | Por qué |
|---|---|---|
| Lenguaje | Java 21 LTS | El equipo ya lo conoce; elimina la curva de aprendizaje en la capa donde vive la complejidad del producto |
| Framework | Spring Boot 3.5 | Recomendado expresamente en el enunciado de la cátedra. Se eligió la 3.5 y no la 4.x: Spring Security cambió sus APIs de configuración en la 4, y copiar un tutorial de JWT escrito para la 3 y que no compile es exactamente el escenario que da 0 |
| Base de datos | PostgreSQL 17 | `NUMERIC` de precisión exacta para el dinero y `JSONB` para los parámetros de cada tipo de regla de promoción |
| Persistencia | Spring Data JPA | Menos código repetitivo, conservando SQL nativo donde los reportes lo pidan |
| Migraciones | Flyway Community | El esquema evoluciona como archivos versionados junto al código |
| Seguridad | Spring Security + JWT | Sin estado de sesión en el servidor; encaja con un cliente de página única |
| Reportes | JasperReports + Apache POI | PDF con diseño y exportación a hoja de cálculo |
| Documentación de API | springdoc-openapi | El esquema que el frontend consume para generar su cliente |
| Pruebas | JUnit 5 · Mockito · Testcontainers | Integración contra un PostgreSQL real, no una base en memoria |

Todo bajo licencia de código abierto. Costo de licenciamiento del proyecto: **$0**.

## Requisitos previos

- **JDK 21** (Temurin o el que prefieras)
- **Maven 3.9+** — o usa el wrapper incluido, `./mvnw`
- **Docker** y **Docker Compose**

Verificación rápida:

```bash
java -version     # debe decir 21
docker --version
```

## Cómo levantarlo

Desde la raíz de `Código Fuente/`, un solo comando levanta la base de datos, el backend y el
frontend:

```bash
docker compose up
```

Para trabajar solo en el backend, con recarga en caliente:

```bash
docker compose up -d postgres      # solo la base de datos
./mvnw spring-boot:run
```

| Servicio | URL |
|---|---|
| API | http://localhost:8080 |
| Documentación interactiva (Swagger UI) | http://localhost:8080/swagger-ui.html |
| Esquema OpenAPI | http://localhost:8080/v3/api-docs |
| PostgreSQL | localhost:5432 · base `sigpan` |

## Variables de entorno

Nunca se comitean. Cada quien parte de `.env.example` y crea su `.env` local, que está en
`.gitignore`.

| Variable | Para qué |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Conexión a PostgreSQL |
| `JWT_SECRET` | Firma de los tokens. Distinto en cada ambiente |
| `JWT_EXPIRATION_MINUTES` | 30, según RNF-06 |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Siembran el primer administrador al arrancar |
| `CORS_ALLOWED_ORIGINS` | **Lista blanca explícita.** Nunca `*` combinado con credenciales |
| `MAIL_HOST`, `MAIL_USER`, `MAIL_PASSWORD` | Correo transaccional de confirmación de pedidos |

Sobre `ADMIN_EMAIL` / `ADMIN_PASSWORD`: siembran el primer administrador al arrancar. Sin eso el
sistema no se puede usar — el rol existe, ninguna cuenta lo tiene, y el único camino para
asignarlo exige ya tener una cuenta con ese rol. Es un bloqueo circular que se resuelve por
diseño, no en producción.

Sobre `CORS_ALLOWED_ORIGINS`: el comodín combinado con `allowCredentials(true)` anula por
completo el control de origen, porque permite que cualquier sitio web —no solo el frontend
legítimo— envíe peticiones con las credenciales de quien tenga la pestaña abierta. Es de las
configuraciones que más fácil se dejan puestas «temporalmente» durante el desarrollo, así que
aquí es un requisito bloqueante desde el Sprint 2, con prueba de integración que confirma que
un origen fuera de la lista no recibe las cabeceras que permiten credenciales.

## Estructura

Los paquetes se organizan **por dominio de negocio**, no por capa técnica. El objetivo es que
todo lo que cambia junto viva junto: al tocar promociones no hay que abrir cuatro paquetes
distintos.

```
src/main/java/sv/edu/ues/sigpan/
├── SigpanApplication.java
├── config/          Seguridad, CORS, OpenAPI, serialización, Jackson
├── shared/          Excepciones, manejo global de errores, utilidades de dinero
├── seguridad/       Usuarios, roles, permisos, JWT, bitácora de auditoría   (CAR-08)
├── catalogo/        Productos, especialidades, precios con historial        (CAR-01)
├── inventario/      Insumos, lotes, kardex, movimientos, alertas            (CAR-02)
├── produccion/      Fórmulas, versiones, órdenes, explosión de materiales   (CAR-03)
├── promociones/     Motor de reglas y su evaluación                         (CAR-04)
├── ventas/          Punto de venta, ventas, anulaciones, corte de caja      (CAR-05)
├── pedidos/         Carrito, pedidos en línea, ciclo de estados             (CAR-06, CAR-07)
├── reportes/        Los dieciséis reportes y las consultas                  (CAR-09)
└── respaldo/        Rutinas de respaldo y restauración                      (CAR-10)

src/main/resources/
├── application.yml
└── db/migration/    V1__esquema_inicial.sql, V2__..., en orden

src/test/java/sv/edu/ues/sigpan/
├── ...IT.java       Integración: HTTP real contra PostgreSQL real
└── ...Test.java     Unitarias: motor de promociones, costeo, utilidades de dinero
```

Dentro de cada paquete de dominio: `controller/`, `service/`, `domain/`, `repository/`, `dto/`.

## Base de datos y migraciones

Cada cambio de esquema es un archivo nuevo en `db/migration/`, nunca una edición de uno
existente. Nomenclatura: `V{n}__descripcion_en_minusculas.sql`.

La suite de integración recrea la base desde cero en cada corrida y Flyway aplica todas las
migraciones antes de que arranque el contexto de Spring. Eso tiene un efecto secundario
deseable: **si una migración se rompe, la suite entera falla al arrancar**, y la verificación
del RNF-18 sale gratis.

## Roles

Seis, definidos en CAR-08.2: `ADMINISTRADOR`, `JEFE_PRODUCCION`, `BODEGUERO`, `CAJERO`,
`DESPACHADOR`, `CLIENTE`.

El permiso se verifica **en el servidor, en cada operación**, no solo en la interfaz. Ocultar
un botón no es un control de acceso. Cada endpoint tiene una prueba de rol permitido y una de
rol denegado.

## Pruebas

```bash
./mvnw -B test                      # toda la suite
./mvnw -B test -Dtest=PromocionesIT # una clase
```

**Nivel unitario** — el motor de promociones y el costeo por fórmula. Son lógica pura,
determinista y con dinero de por medio: el lugar ideal para pruebas densas y baratas, sin
levantar Spring. El motor se prueba contra la tabla de decisión de diez escenarios que está en
`../../Anexos/gestion-de-calidad/05-estrategia-de-pruebas.md`, **escrita antes de
implementarlo**.

**Nivel integración** — cada `*IT.java` levanta el contexto completo y hace peticiones HTTP
reales contra un PostgreSQL real en Testcontainers, con JWT obtenidos por login real. Nunca
contra H2: una base en memoria no valida un `NUMERIC(12,2)` igual que PostgreSQL, y el dinero
es el punto donde no podemos permitirnos esa diferencia.

### La regla de las pruebas

**Se escriben leyendo el criterio de aceptación en Jira, no leyendo el código.** Si al
ejecutarla el código falla, el defecto es del código.

Y cada prueba nueva se verifica por mutación antes de aceptarla: se rompe a propósito el
comportamiento que dice proteger, se confirma el rojo, se revierte, se confirma el verde. La
mutación aplicada se menciona en el cuerpo del mensaje de commit.

Los nombres de las pruebas son frases legibles en español, porque el nombre de la prueba es la
documentación que se lee cuando falla:

```java
@Test void laLiquidacionNoSeActivaAntesDeLaHoraConfigurada() { … }
@Test void anularUnaVentaDevuelveElInventarioYNoBorraLaFila() { … }
@Test void elCosteoHistoricoUsaLaVersionDeFormulaDeEseMomento() { … }
```

## Decisiones de dominio que este repositorio debe respetar

Están decididas por escrito **antes** de programar, en
`../../Anexos/gestion-de-calidad/03-decisiones-de-dominio.md`. Las que más afectan al backend:

| ID | Regla |
|---|---|
| **DD-01** | Anular una venta conserva la fila con estado `ANULADA` y genera un movimiento inverso de inventario. **Nunca un `DELETE`** |
| **DD-02** | Descontinuar un producto, insumo o cliente es un cambio de estado. Ninguna de esas filas se borra jamás: hay ventas históricas apuntando a ellas |
| **DD-03** | La orden de producción guarda el id de la **versión de fórmula** con la que se confirmó. El costeo histórico usa esa versión, no la vigente hoy |
| **DD-04** | Las promociones no se acumulan. Se evalúan todas sobre la canasta completa, gana la de menor total, y el desempate es determinista |
| **DD-06** | Merma de proceso y merma de bodega son dos conceptos distintos y van separados en el modelo |
| **DD-07** | Disponibilidad = producción − ventas de mostrador − ventas en línea entregadas − **reservas de pedidos confirmados** |
| **DD-08** | `NUMERIC(12,2)` y `BigDecimal` con `RoundingMode.HALF_UP`. **Nunca `double` ni `float` para dinero** |
| **DD-09** | Cada línea de venta guarda el precio y el costo unitario del momento, copiados como valor |
| **DD-10** | En una actualización, un campo ausente significa «no lo estoy tocando», nunca «bórralo» |

Si una historia obliga a decidir qué significa una palabra que no está en esa lista, **la
decisión se escribe ahí antes de escribirse aquí**.

## Convenciones

- **Español** en comentarios, nombres de prueba y mensajes de commit.
- El mensaje de commit explica el **porqué**, no el qué — el diff ya dice qué cambió. Referencia
  la clave de la historia: `feat(SIG-23): la explosión de materiales aplica la merma de la fórmula`.
- Se agrupa por cambio completo, no por archivo ni por paso intermedio.
- Una rama por historia, nombrada con su clave. Se incorpora a la principal solo por solicitud
  de cambios **revisada y aprobada por un integrante distinto del autor**.
- **Nunca se serializa una entidad JPA directamente.** Siempre un DTO. Devolver la entidad tal
  cual es como viajan hacia afuera el hash de la contraseña y cualquier campo interno que a
  nadie se le ocurrió que estaba ahí.

## Integración continua

`ci.yml` corre en cada push y en cada solicitud de cambio: la suite completa contra un
PostgreSQL real, el escaneo de dependencias vulnerables, la cobertura de la capa de dominio
contra el piso del 60 %, y la comparación del esquema OpenAPI versionado contra el generado.

Ese último paso es el que detecta que alguien cambió la forma de una respuesta sin regenerar el
cliente del frontend — la única forma de atrapar esa divergencia, porque ninguna de las dos
suites de pruebas puede verla.

Cada gate se acepta solo después de **romperlo a propósito y confirmar que bloquea**. Un
quality gate que nadie ha visto fallar es indistinguible de uno que no existe.

## Qué no hacer

Lista corta y concreta. Cada punto corresponde a una clase de fallo documentada en
`../../Anexos/gestion-de-calidad/07-registro-de-defectos.md`:

- No aceptar el rol desde el cuerpo de una petición de registro. Se asigna en el servidor.
- No tomar la identidad del cuerpo de la petición. Sale del token, siempre.
- No devolver una entidad JPA. DTO, siempre.
- No guardar una contraseña sin pasarla por el `PasswordEncoder`.
- No dejar `*` en CORS junto a credenciales habilitadas.
- No comitear un secreto. Ni una vez, ni «temporalmente».
- No escribir una prueba mirando la implementación.

## Documentación relacionada

| Documento | Qué responde |
|---|---|
| `../../Anexos/gestion-de-calidad/03-decisiones-de-dominio.md` | Qué significa cada palabra ambigua de las historias |
| `../../Anexos/gestion-de-calidad/04-definicion-de-terminado.md` | Las nueve condiciones para pasar una historia a LISTO |
| `../../Anexos/gestion-de-calidad/05-estrategia-de-pruebas.md` | Qué nivel prueba qué, y la tabla de decisión del motor de promociones |
| `../../Anexos/gestion-de-calidad/09-quality-gates.md` | Qué bloquea una fusión |
| `../../Anexos/artefactos-scrum/SIGPAN-backlog-jira.csv` | Las 55 historias con sus criterios de aceptación |
| `../../Documentos/Grupo3_CARNETS_Etapa1.docx` | Visión del proyecto: características CAR-01 a CAR-10 y requisitos no funcionales |
