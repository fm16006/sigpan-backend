-- Categoria opcional del combo, para ubicarlo en el punto de venta. Los combos existentes quedan sin categoria.
-- La restriccion se crea con nombre propio y solo si no existe: no depende de nombres generados por Hibernate.
ALTER TABLE combos ADD COLUMN IF NOT EXISTS categoria_id INTEGER NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_combos_categoria') THEN
        ALTER TABLE combos
            ADD CONSTRAINT fk_combos_categoria FOREIGN KEY (categoria_id) REFERENCES categorias (id);
    END IF;
END
$$;
