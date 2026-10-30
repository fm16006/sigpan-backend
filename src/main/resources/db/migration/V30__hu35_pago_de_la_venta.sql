-- HU-35: medio de pago, efectivo recibido, parte con tarjeta y cambio de cada venta.
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS metodo_pago VARCHAR(20);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS efectivo_recibido NUMERIC(10, 2);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS monto_tarjeta NUMERIC(10, 2);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS cambio NUMERIC(10, 2);

-- Ventas de mostrador anteriores: se asume efectivo exacto.
UPDATE ventas
SET metodo_pago = 'EFECTIVO', efectivo_recibido = total, monto_tarjeta = 0, cambio = 0
WHERE metodo_pago IS NULL
  AND tipo = 'MOSTRADOR';

UPDATE ventas
SET metodo_pago = 'EFECTIVO'
WHERE metodo_pago IS NULL
  AND tipo = 'EN_LINEA';
