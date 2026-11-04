-- DEF-22: el valor posterior de la bitacora deja de tener tope (como valor_anterior desde HU-04).
-- Con VARCHAR(1000) toda compra de 4 o mas lineas fallaba al guardar su registro en la bitacora.
-- El cambio de tipo reescribe la tabla sin disparar el trigger de bitacora inalterable (V39).
ALTER TABLE logs ALTER COLUMN valor TYPE TEXT;
