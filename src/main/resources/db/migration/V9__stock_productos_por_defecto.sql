-- productos.stock ya no se usa; se borrara cuando el backend desplegado deje de escribirla.
ALTER TABLE productos
    ALTER COLUMN stock SET DEFAULT 0;
