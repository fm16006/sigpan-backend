-- HU-39: retiro o entrega, con fecha y hora, direccion y telefono.
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS modalidad VARCHAR(10);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS fecha_programada TIMESTAMP;
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS direccion_entrega VARCHAR(255);
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS telefono_contacto VARCHAR(30);

UPDATE ventas SET modalidad = 'RETIRO' WHERE tipo = 'EN_LINEA' AND modalidad IS NULL;

-- HU-41: quien hizo cada cambio de estado.
ALTER TABLE pedido_estado ADD COLUMN IF NOT EXISTS usuario_id INTEGER REFERENCES usuarios (id);
CREATE INDEX IF NOT EXISTS ix_pedido_estado_venta ON pedido_estado (venta_id, fecha);
