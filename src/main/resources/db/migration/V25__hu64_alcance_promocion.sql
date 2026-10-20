-- HU-64: alcance de una promocion (todos los productos, categorias o productos especificos).
-- En produccion el esquema original lo creo Hibernate: no se depende de nombres generados; las
-- restricciones e indices nuevos llevan nombre propio y se crean solo si no existen.

-- Las promociones existentes quedan en PRODUCTOS y conservan los productos de promocion_producto.
ALTER TABLE promociones ADD COLUMN IF NOT EXISTS alcance VARCHAR(20) NOT NULL DEFAULT 'PRODUCTOS';

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_promociones_alcance') THEN
        ALTER TABLE promociones
            ADD CONSTRAINT ck_promociones_alcance CHECK (alcance IN ('TODOS', 'CATEGORIAS', 'PRODUCTOS'));
    END IF;
END
$$;

-- Categorias alcanzadas por una promocion de alcance CATEGORIAS.
CREATE TABLE IF NOT EXISTS promocion_categoria (
    promocion_id INTEGER NOT NULL,
    categoria_id INTEGER NOT NULL,
    CONSTRAINT pk_promocion_categoria PRIMARY KEY (promocion_id, categoria_id)
);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_promocion_categoria_promocion') THEN
        ALTER TABLE promocion_categoria
            ADD CONSTRAINT fk_promocion_categoria_promocion
            FOREIGN KEY (promocion_id) REFERENCES promociones (id);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_promocion_categoria_categoria') THEN
        ALTER TABLE promocion_categoria
            ADD CONSTRAINT fk_promocion_categoria_categoria
            FOREIGN KEY (categoria_id) REFERENCES categorias (id);
    END IF;
END
$$;

CREATE INDEX IF NOT EXISTS ix_promocion_categoria_categoria ON promocion_categoria (categoria_id);
