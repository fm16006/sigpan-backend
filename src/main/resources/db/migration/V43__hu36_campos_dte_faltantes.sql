-- HU-36: campos del esquema DTE de Hacienda (factura 01 v1 y credito fiscal 03 v3) que faltaban en V35.
-- No se transmite: el sello de recepcion queda nulo. Todas las columnas son nulas para no romper datos viejos.
-- Ninguna es un monto de dinero.

-- Emisor: actividad economica (CAT-019; la descripcion es el giro), ubicacion (CAT-012 y CAT-013)
-- y tipo de establecimiento (CAT-009).
ALTER TABLE empresa ADD COLUMN IF NOT EXISTS cod_actividad VARCHAR(6);
ALTER TABLE empresa ADD COLUMN IF NOT EXISTS departamento VARCHAR(2);
ALTER TABLE empresa ADD COLUMN IF NOT EXISTS municipio VARCHAR(2);
ALTER TABLE empresa ADD COLUMN IF NOT EXISTS tipo_establecimiento VARCHAR(2);

-- Identificacion del documento: version del esquema, ambiente (00 pruebas), modelo (1 previo)
-- y tipo de operacion (1 normal, 2 contingencia).
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS version_dte SMALLINT;
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS ambiente VARCHAR(2);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS tipo_modelo SMALLINT;
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS tipo_operacion SMALLINT;

-- Receptor: actividad economica, nombre comercial (credito fiscal), direccion y telefono.
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS receptor_cod_actividad VARCHAR(6);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS receptor_desc_actividad VARCHAR(150);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS receptor_nombre_comercial VARCHAR(150);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS receptor_departamento VARCHAR(2);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS receptor_municipio VARCHAR(2);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS receptor_direccion VARCHAR(200);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS receptor_telefono VARCHAR(30);

-- Resumen: total en letras (texto, no monto) y sello de recepcion que devolveria Hacienda.
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS total_letras VARCHAR(200);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS sello_recepcion VARCHAR(40);

-- Cuerpo del documento: tipo de item (CAT-011, 1 bien) y unidad de medida (CAT-014, 59 unidad).
ALTER TABLE venta_detalle ADD COLUMN IF NOT EXISTS tipo_item SMALLINT;
ALTER TABLE venta_detalle ADD COLUMN IF NOT EXISTS uni_medida SMALLINT;

-- Ventas anteriores: la identificacion que tenian implicita. El total en letras se calcula al consultarlas.
UPDATE ventas
SET version_dte    = CASE WHEN tipo_dte = '03' THEN 3 ELSE 1 END,
    ambiente       = '00',
    tipo_modelo    = 1,
    tipo_operacion = 1
WHERE tipo_dte IS NOT NULL AND version_dte IS NULL;

-- Lineas anteriores: todo lo vendido son bienes; la unidad sale de la unidad de venta del producto.
-- El trigger de V33 lo permite porque estas columnas todavia no estan en su lista.
UPDATE venta_detalle d
SET tipo_item  = 1,
    uni_medida = CASE lower(trim(p.unidad_venta))
                     WHEN 'unidad' THEN 59 WHEN 'unidades' THEN 59 WHEN 'pieza' THEN 59 WHEN 'piezas' THEN 59
                     WHEN 'docena' THEN 58 WHEN 'docenas' THEN 58
                     WHEN 'ciento' THEN 57
                     WHEN 'libra' THEN 36 WHEN 'libras' THEN 36 WHEN 'lb' THEN 36
                     WHEN 'kilogramo' THEN 34 WHEN 'kilogramos' THEN 34 WHEN 'kg' THEN 34
                     WHEN 'gramo' THEN 39 WHEN 'gramos' THEN 39 WHEN 'g' THEN 39
                     WHEN 'onza' THEN 38 WHEN 'onzas' THEN 38 WHEN 'oz' THEN 38
                     WHEN 'litro' THEN 23 WHEN 'litros' THEN 23
                     WHEN 'botella' THEN 24 WHEN 'botellas' THEN 24
                     ELSE 99 END
FROM productos p
WHERE p.id = d.producto_id AND d.tipo_item IS NULL;

-- HU-31: el tipo de item y la unidad quedan fijos como el resto de la linea.
CREATE OR REPLACE FUNCTION fn_venta_detalle_inmutable() RETURNS trigger AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'La linea de venta % es inmutable', OLD.id;
    END IF;
    IF NEW.venta_id IS DISTINCT FROM OLD.venta_id
        OR NEW.producto_id IS DISTINCT FROM OLD.producto_id
        OR NEW.cantidad IS DISTINCT FROM OLD.cantidad
        OR NEW.precio IS DISTINCT FROM OLD.precio
        OR NEW.descuento IS DISTINCT FROM OLD.descuento
        OR NEW.subtotal IS DISTINCT FROM OLD.subtotal
        OR NEW.exento IS DISTINCT FROM OLD.exento
        OR NEW.regla_aplicada IS DISTINCT FROM OLD.regla_aplicada
        OR NEW.tipo_item IS DISTINCT FROM OLD.tipo_item
        OR NEW.uni_medida IS DISTINCT FROM OLD.uni_medida
        -- el costo solo se puede rellenar si estaba vacio
        OR (OLD.costo_unitario IS NOT NULL AND NEW.costo_unitario IS DISTINCT FROM OLD.costo_unitario) THEN
        RAISE EXCEPTION 'La linea de venta % es inmutable', OLD.id;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;
