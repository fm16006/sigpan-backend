-- Cierre Sprint 1: fecha planificada, documento de entrada, ficha de producto y unidad de formula.

-- HU-20: fecha planificada de la orden de produccion
ALTER TABLE producciones
    ADD COLUMN fecha_planificada DATE;

UPDATE producciones
SET fecha_planificada = fecha::date;

ALTER TABLE producciones
    ALTER COLUMN fecha_planificada SET NOT NULL;

-- HU-11: documento de respaldo del movimiento de inventario de insumos
ALTER TABLE movimientos_inventario
    ADD COLUMN documento VARCHAR(50);

-- HU-05: ficha completa del producto
ALTER TABLE productos
    ADD COLUMN codigo        VARCHAR(30),
    ADD COLUMN unidad_venta  VARCHAR(30),
    ADD COLUMN alergenos     VARCHAR(255),
    ADD COLUMN especialidad  VARCHAR(30);

UPDATE productos
SET codigo       = 'PROD-' || LPAD(id::text, 4, '0'),
    unidad_venta = 'unidad',
    especialidad = 'PAN_DULCE';

ALTER TABLE productos
    ALTER COLUMN codigo       SET NOT NULL,
    ALTER COLUMN unidad_venta SET NOT NULL,
    ALTER COLUMN especialidad SET NOT NULL,
    ADD CONSTRAINT uk_productos_codigo UNIQUE (codigo),
    ADD CONSTRAINT ck_productos_especialidad CHECK (
        especialidad IN ('PAN_FRANCES', 'PAN_DULCE', 'REPOSTERIA', 'PASTELERIA', 'BOCADILLOS')
    );

-- HU-16: unidad de medida del detalle de formula (unidad base del insumo)
ALTER TABLE formula_detalle
    ADD COLUMN unidad_medida VARCHAR(30);

UPDATE formula_detalle fd
SET unidad_medida = mp.unidad_medida
FROM materias_primas mp
WHERE mp.id = fd.materia_prima_id;

ALTER TABLE formula_detalle
    ALTER COLUMN unidad_medida SET NOT NULL;
