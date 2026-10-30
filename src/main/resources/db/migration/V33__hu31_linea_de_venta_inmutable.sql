-- HU-31: el descuento, la regla y los importes de una linea de venta no cambian una vez registrada.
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
        -- el costo solo se puede rellenar si estaba vacio
        OR (OLD.costo_unitario IS NOT NULL AND NEW.costo_unitario IS DISTINCT FROM OLD.costo_unitario) THEN
        RAISE EXCEPTION 'La linea de venta % es inmutable', OLD.id;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS tg_venta_detalle_inmutable ON venta_detalle;
CREATE TRIGGER tg_venta_detalle_inmutable
    BEFORE UPDATE OR DELETE ON venta_detalle
    FOR EACH ROW EXECUTE FUNCTION fn_venta_detalle_inmutable();
