-- HU-06: historial de precios; HU-55: encargos; HU-37: anulacion; HU-15: direcciones del cliente.

CREATE TABLE IF NOT EXISTS precios_producto (
    id            SERIAL PRIMARY KEY,
    producto_id   INTEGER        NOT NULL REFERENCES productos (id) ON DELETE CASCADE,
    precio        NUMERIC(10, 2) NOT NULL,
    vigente_desde TIMESTAMP      NOT NULL DEFAULT now(),
    vigente_hasta TIMESTAMP,
    usuario_id    INTEGER REFERENCES usuarios (id)
);

-- Un solo precio vigente por producto.
CREATE UNIQUE INDEX IF NOT EXISTS uq_precio_vigente ON precios_producto (producto_id) WHERE vigente_hasta IS NULL;

-- El precio actual arranca vigente desde la primera venta del producto (o desde hoy si nunca se vendio).
INSERT INTO precios_producto (producto_id, precio, vigente_desde)
SELECT p.id, p.precio,
       COALESCE((SELECT MIN(v.fecha) FROM venta_detalle d JOIN ventas v ON v.id = d.venta_id
                 WHERE d.producto_id = p.id), now())
FROM productos p
WHERE NOT EXISTS (SELECT 1 FROM precios_producto x WHERE x.producto_id = p.id);

ALTER TABLE productos ADD COLUMN IF NOT EXISTS anticipacion_horas INTEGER CHECK (anticipacion_horas > 0);

ALTER TABLE ventas
    ADD COLUMN IF NOT EXISTS encargo BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS motivo_anulacion VARCHAR(255),
    ADD COLUMN IF NOT EXISTS fecha_anulacion TIMESTAMP,
    ADD COLUMN IF NOT EXISTS anulada_por INTEGER REFERENCES usuarios (id),
    ADD COLUMN IF NOT EXISTS autorizada_por INTEGER REFERENCES usuarios (id);

CREATE TABLE IF NOT EXISTS direcciones_cliente (
    id             SERIAL PRIMARY KEY,
    usuario_id     INTEGER      NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    alias          VARCHAR(40)  NOT NULL,
    direccion      VARCHAR(255) NOT NULL,
    referencia     VARCHAR(255),
    telefono       VARCHAR(30),
    predeterminada BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_direccion_predeterminada
    ON direcciones_cliente (usuario_id) WHERE predeterminada;
