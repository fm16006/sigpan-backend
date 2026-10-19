-- HU-04: bitacora de operaciones sensibles con valor anterior y posterior.
-- La columna "valor" conserva su nombre por compatibilidad: desde HU-04 guarda el valor posterior.
ALTER TABLE logs
    ADD COLUMN valor_anterior TEXT;

-- Eventos nuevos de la bitacora (mismo patron que V8).
INSERT INTO eventos (titulo, descripcion, estado)
SELECT nuevo.titulo, nuevo.descripcion, TRUE
FROM (VALUES
          ('CAMBIO_PRECIO', 'Cambio del precio de un producto'),
          ('AJUSTE_INVENTARIO', 'Ajuste manual del inventario'),
          ('ANULACION_VENTA', 'Anulacion de una venta o pedido'),
          ('CAMBIO_ROL', 'Cambio de rol de un usuario'),
          ('CAMBIO_PERMISOS', 'Cambio en la definicion de un rol')
     ) AS nuevo (titulo, descripcion)
WHERE NOT EXISTS (SELECT 1 FROM eventos e WHERE e.titulo = nuevo.titulo);
