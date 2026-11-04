-- DEF-22: el valor posterior de la bitacora deja de tener tope (como valor_anterior desde HU-04).
-- Con VARCHAR(1000) toda compra de 4 o mas lineas fallaba al guardar su registro en la bitacora.
-- El cambio de tipo reescribe la tabla sin disparar el trigger de bitacora inalterable (V39).
ALTER TABLE logs ALTER COLUMN valor TYPE TEXT;

-- HU-31: los montos y el cobro de una venta no cambian una vez registrada (la cabecera, como sus lineas en V33).
-- Siguen permitidos los cambios de estado, la anulacion (motivo, fecha, quien anula y quien autoriza),
-- el historial del pedido, los datos de entrega y del receptor del DTE.
CREATE OR REPLACE FUNCTION fn_venta_montos_inmutables() RETURNS trigger AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'La venta % es inmutable', OLD.id;
    END IF;
    IF NEW.subtotal IS DISTINCT FROM OLD.subtotal
        OR NEW.descuento IS DISTINCT FROM OLD.descuento
        OR NEW.total IS DISTINCT FROM OLD.total
        OR NEW.ventas_gravadas IS DISTINCT FROM OLD.ventas_gravadas
        OR NEW.ventas_exentas IS DISTINCT FROM OLD.ventas_exentas
        OR NEW.iva IS DISTINCT FROM OLD.iva
        OR NEW.tasa_iva_aplicada IS DISTINCT FROM OLD.tasa_iva_aplicada
        OR NEW.aplica_iva IS DISTINCT FROM OLD.aplica_iva
        OR NEW.iva_incluido IS DISTINCT FROM OLD.iva_incluido
        OR NEW.metodo_pago IS DISTINCT FROM OLD.metodo_pago
        OR NEW.efectivo_recibido IS DISTINCT FROM OLD.efectivo_recibido
        OR NEW.monto_tarjeta IS DISTINCT FROM OLD.monto_tarjeta
        OR NEW.cambio IS DISTINCT FROM OLD.cambio THEN
        RAISE EXCEPTION 'Los montos de la venta % son inmutables', OLD.id;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS tg_venta_montos_inmutables ON ventas;
CREATE TRIGGER tg_venta_montos_inmutables
    BEFORE UPDATE OR DELETE ON ventas
    FOR EACH ROW EXECUTE FUNCTION fn_venta_montos_inmutables();
