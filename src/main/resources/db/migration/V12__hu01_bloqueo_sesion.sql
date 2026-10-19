-- HU-01: bloqueo de la cuenta tras intentos fallidos de inicio de sesion
ALTER TABLE usuarios
    ADD COLUMN intentos_fallidos INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN bloqueado_hasta   TIMESTAMP(6) WITH TIME ZONE;

-- HU-01: ventana de inactividad del token de refresco (ultima emision o renovacion)
ALTER TABLE tokens_refresco
    ADD COLUMN ultima_actividad TIMESTAMP(6) WITH TIME ZONE;

UPDATE tokens_refresco
SET ultima_actividad = creado_en;

ALTER TABLE tokens_refresco
    ALTER COLUMN ultima_actividad SET NOT NULL;
