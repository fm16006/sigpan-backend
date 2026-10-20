-- HU-49 (DD-09): cada linea de venta guarda el costo unitario vigente al momento de la venta, copiado como valor,
-- para que la rentabilidad historica (RS-03, RS-04) no cambie cuando cambia el costo de los insumos.
-- La columna es nula en las lineas anteriores que no se pudieron rellenar.
ALTER TABLE venta_detalle ADD COLUMN IF NOT EXISTS costo_unitario NUMERIC(12, 4);

-- Las ventas ya registradas dejaron su movimiento de SALIDA ("Venta #<id>") con el costo promedio vigente de ese
-- momento: de ahi se copia el costo a la linea. Idempotente: solo toca las lineas que aun no lo tienen.
UPDATE venta_detalle d
SET costo_unitario = m.costo_final
FROM ventas v,
     movimientos_producto m
         JOIN inventario_producto i ON i.id = m.inventario_id
WHERE d.costo_unitario IS NULL
  AND v.id = d.venta_id
  AND m.tipo = 'SALIDA'
  AND m.motivo = 'Venta #' || v.id
  AND m.sucursal_id = v.sucursal_id
  AND i.producto_id = d.producto_id;
