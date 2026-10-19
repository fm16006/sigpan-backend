-- HU-58: todo producto es ELABORADO (se produce con formula) o REVENTA (se compra ya hecho).
-- Los productos existentes pasan a ELABORADO.
ALTER TABLE productos
    ADD COLUMN IF NOT EXISTS tipo VARCHAR(20) NOT NULL DEFAULT 'ELABORADO';

ALTER TABLE productos
    ADD CONSTRAINT ck_productos_tipo CHECK (tipo IN ('ELABORADO', 'REVENTA'));
