-- HU-51: totales de control. Se corren en produccion y en la copia restaurada; deben coincidir.
-- Uso: psql -v dia=AAAA-MM-DD -f totales-control.sql
\pset footer off
SELECT 'ventas del dia'        AS control, count(*)::text AS valor FROM ventas
 WHERE fecha >= :'dia'::date AND fecha < :'dia'::date + 1
UNION ALL
SELECT 'total vendido del dia', COALESCE(sum(total), 0)::text FROM ventas
 WHERE fecha >= :'dia'::date AND fecha < :'dia'::date + 1 AND estado NOT IN ('CANCELADO', 'ANULADA')
UNION ALL
SELECT 'lineas de venta',       count(*)::text FROM venta_detalle
UNION ALL
SELECT 'movimientos materia prima', count(*)::text FROM movimientos_inventario
UNION ALL
SELECT 'movimientos producto',  count(*)::text FROM movimientos_producto
UNION ALL
SELECT 'existencia productos',  COALESCE(sum(cantidad), 0)::text FROM inventario_producto
UNION ALL
SELECT 'producciones',          count(*)::text FROM producciones
UNION ALL
SELECT 'usuarios',              count(*)::text FROM usuarios
UNION ALL
SELECT 'bitacora',              count(*)::text FROM logs
UNION ALL
SELECT 'migracion flyway',      max(version) FROM flyway_schema_history WHERE success;
