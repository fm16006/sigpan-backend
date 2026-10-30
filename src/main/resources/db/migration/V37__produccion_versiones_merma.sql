-- HU-17: versiones de la formula; HU-21: lo obtenido y la merma; HU-22: constancia de faltantes.

ALTER TABLE formulas ADD COLUMN IF NOT EXISTS version INTEGER NOT NULL DEFAULT 1;

CREATE TABLE IF NOT EXISTS formula_versiones (
    id            SERIAL PRIMARY KEY,
    formula_id    INTEGER   NOT NULL REFERENCES formulas (id) ON DELETE CASCADE,
    version       INTEGER   NOT NULL,
    vigente_desde TIMESTAMP NOT NULL DEFAULT now(),
    contenido     TEXT      NOT NULL,
    usuario_id    INTEGER REFERENCES usuarios (id),
    CONSTRAINT uq_formula_version UNIQUE (formula_id, version)
);

-- Version 1 con lo que cada formula tiene hoy.
INSERT INTO formula_versiones (formula_id, version, contenido)
SELECT f.id, 1, json_build_object(
        'nombre', f.nombre,
        'cantidadProduccion', f.cantidad_producida,
        'porcentajeMerma', f.porcentaje_merma,
        'detalles', COALESCE((SELECT json_agg(json_build_object(
                'materiaPrimaId', d.materia_prima_id,
                'materiaPrima', m.nombre,
                'cantidad', d.cantidad,
                'unidadMedida', d.unidad_medida) ORDER BY m.nombre)
            FROM formula_detalle d JOIN materias_primas m ON m.id = d.materia_prima_id
            WHERE d.formula_id = f.id), '[]'::json))::text
FROM formulas f
WHERE NOT EXISTS (SELECT 1 FROM formula_versiones v WHERE v.formula_id = f.id);

ALTER TABLE producciones
    ADD COLUMN IF NOT EXISTS formula_version INTEGER,
    ADD COLUMN IF NOT EXISTS cantidad_obtenida NUMERIC(10, 3),
    ADD COLUMN IF NOT EXISTS merma_proceso NUMERIC(10, 3),
    ADD COLUMN IF NOT EXISTS faltantes VARCHAR(500);

UPDATE producciones SET formula_version = 1 WHERE formula_version IS NULL;
