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
