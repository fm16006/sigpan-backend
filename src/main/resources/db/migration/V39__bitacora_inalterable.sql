-- CAR-08.4: la bitacora solo admite inserciones.
CREATE OR REPLACE FUNCTION fn_bitacora_inalterable() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'La bitacora es inalterable';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS tg_bitacora_inalterable ON logs;
CREATE TRIGGER tg_bitacora_inalterable
    BEFORE UPDATE OR DELETE ON logs
    FOR EACH ROW EXECUTE FUNCTION fn_bitacora_inalterable();
