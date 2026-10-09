-- V1: esquema inicial del andamiaje (BOOT-BE).
--
-- No crea tablas de dominio: los nueve paquetes de negocio nacen con su primera historia
-- de usuario (ver README del repositorio). Esta migración solo prueba que Flyway corre
-- contra PostgreSQL 17 desde una base vacía y habilita pgcrypto, que todo el modelo de
-- datos futuro usará para generar identificadores UUID por fila.
CREATE EXTENSION IF NOT EXISTS "pgcrypto";
