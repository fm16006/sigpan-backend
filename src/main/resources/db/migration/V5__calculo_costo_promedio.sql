
-- 1. Actualizar inventario de materias primas
ALTER TABLE inventario_materia_prima
    ADD COLUMN costo_inicial NUMERIC(12, 4) NOT NULL DEFAULT 0,
    ADD COLUMN costo_final NUMERIC(12, 4) NOT NULL DEFAULT 0,
    DROP COLUMN cantidad_minima;

-- 2. Actualizar inventario de productos
ALTER TABLE inventario_producto
    ADD COLUMN costo_inicial NUMERIC(12, 4) NOT NULL DEFAULT 0,
    ADD COLUMN costo_final NUMERIC(12, 4) NOT NULL DEFAULT 0,
    DROP COLUMN cantidad_minima;

-- 3. Agregar stock mínimo a los productos
ALTER TABLE productos
    ADD COLUMN stock_minimo INTEGER NOT NULL DEFAULT 1;

