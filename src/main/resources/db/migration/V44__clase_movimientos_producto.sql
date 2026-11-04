-- HU-21: clase del movimiento de producto terminado, como en los insumos (V36). La produccion deja PRODUCCION
-- en la entrada y MERMA_PROCESO en la diferencia contra lo planificado (DD-06); los ajustes manuales, MERMA o AJUSTE.
ALTER TABLE movimientos_producto
    ADD COLUMN IF NOT EXISTS clase VARCHAR(20);

-- Las entradas de producciones ya terminadas.
UPDATE movimientos_producto SET clase = 'PRODUCCION'
WHERE clase IS NULL AND tipo = 'ENTRADA' AND motivo ~ '^Produccion #[0-9]+$';

-- Las salidas de insumos que descargaron esas producciones.
UPDATE movimientos_inventario SET clase = 'PRODUCCION'
WHERE clase IS NULL AND tipo = 'SALIDA' AND motivo ~ '^Produccion #[0-9]+ de ';
