
-- 1. Actualizar inventario de materias primas
ALTER TABLE inventario_materia_prima
DROP COLUMN costo_inicial,
DROP COLUMN costo_final;

-- 2. Actualizar inventario de productos
ALTER TABLE inventario_producto
DROP COLUMN costo_inicial,
DROP COLUMN costo_final;


-- 3. Actualizar inventario de materias primas
ALTER TABLE movimientos_inventario
    ADD COLUMN costo_inicial NUMERIC(12, 4) NOT NULL DEFAULT 0,
    ADD COLUMN costo_final NUMERIC(12, 4) NOT NULL DEFAULT 0;

-- 4. Actualizar inventario de productos
ALTER TABLE movimientos_producto
    ADD COLUMN costo_inicial NUMERIC(12, 4) NOT NULL DEFAULT 0,
    ADD COLUMN costo_final NUMERIC(12, 4) NOT NULL DEFAULT 0;

