-- Canales de venta por producto: interruptores manuales para el punto de venta y la tienda en linea.
-- Los productos existentes quedan habilitados en ambos canales. No depende de nombres de restricciones.
ALTER TABLE productos ADD COLUMN IF NOT EXISTS disponible_pos BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE productos ADD COLUMN IF NOT EXISTS disponible_tienda BOOLEAN NOT NULL DEFAULT TRUE;
