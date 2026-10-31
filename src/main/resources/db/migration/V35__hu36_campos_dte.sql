-- HU-36: campos del esquema DTE (no se transmite a Hacienda).
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS tipo_dte VARCHAR(2);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS numero_control VARCHAR(31);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS codigo_generacion VARCHAR(36);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS condicion_operacion SMALLINT;
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS receptor_nombre VARCHAR(250);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS receptor_tipo_documento VARCHAR(2);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS receptor_num_documento VARCHAR(20);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS receptor_nrc VARCHAR(10);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS receptor_correo VARCHAR(100);

CREATE SEQUENCE IF NOT EXISTS seq_dte_01;
CREATE SEQUENCE IF NOT EXISTS seq_dte_03;

-- Ventas anteriores: consumidor final, contado, numeradas en orden.
UPDATE ventas v
SET tipo_dte            = '01',
    condicion_operacion = 1,
    codigo_generacion   = upper(gen_random_uuid()::text),
    numero_control      = 'DTE-01-' || 'M' || lpad(v.sucursal_id::text, 3, '0')
                          || 'P' || lpad(COALESCE(v.caja_id, 0)::text, 3, '0')
                          || '-' || lpad(n.correlativo::text, 15, '0')
FROM (SELECT id, row_number() OVER (ORDER BY id) AS correlativo FROM ventas WHERE numero_control IS NULL) n
WHERE v.id = n.id;

SELECT setval('seq_dte_01', GREATEST((SELECT count(*) FROM ventas WHERE tipo_dte = '01'), 1),
              (SELECT count(*) FROM ventas WHERE tipo_dte = '01') > 0);

CREATE UNIQUE INDEX IF NOT EXISTS ux_ventas_numero_control ON ventas (numero_control);
CREATE UNIQUE INDEX IF NOT EXISTS ux_ventas_codigo_generacion ON ventas (codigo_generacion);
