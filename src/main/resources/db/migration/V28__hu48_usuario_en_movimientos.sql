-- HU-48 (RD-01, kardex detallado): quien hizo cada movimiento de materia prima.
-- Hasta ahora el usuario solo quedaba en la bitacora; el kardex necesita tenerlo en el propio movimiento.
-- La columna es opcional: los procesos del sistema y los movimientos anteriores a esta migracion no la tienen.
-- En produccion el esquema original lo creo Hibernate: todo lo nuevo lleva nombre propio e IF NOT EXISTS.
ALTER TABLE movimientos_inventario
    ADD COLUMN IF NOT EXISTS usuario_id INTEGER REFERENCES usuarios (id);

CREATE INDEX IF NOT EXISTS ix_mov_inventario_inventario_fecha
    ON movimientos_inventario (inventario_id, fecha, id);

-- Relleno de los movimientos existentes, con lo que la bitacora y los traslados ya saben (mejor esfuerzo;
-- lo que no se pueda determinar queda sin usuario y el reporte lo muestra como "—").

-- 1) Traslados: el documento TRA-... identifica al traslado y este guarda su usuario.
UPDATE movimientos_inventario m
SET usuario_id = t.usuario_id
FROM traslados t
WHERE m.usuario_id IS NULL
  AND t.usuario_id IS NOT NULL
  AND m.documento IS NOT NULL
  AND m.documento = t.documento;

-- 2) Movimientos de la bitacora (compras, produccion, ajustes de entrada...): el registro
--    REGISTRO_INFORMACION "se ha hecho ENTRADA|SALIDA para ..." guarda el movimiento como JSON que empieza con su id.
UPDATE movimientos_inventario m
SET usuario_id = l.usuario_id
FROM (
    SELECT DISTINCT ON (movimiento_id) movimiento_id, usuario_id
    FROM (
        SELECT (substring(lg.valor FROM '^\{"id":(\d+),"inventarioId":\d+,"materiaPrimaId":'))::INTEGER AS movimiento_id,
               lg.usuario_id,
               lg.id AS log_id
        FROM logs lg
        JOIN eventos e ON e.id = lg.evento_id
        WHERE e.titulo = 'REGISTRO_INFORMACION'
          AND lg.mensaje LIKE 'se ha hecho % para %'
          AND lg.valor ~ '^\{"id":\d+,"inventarioId":\d+,"materiaPrimaId":'
    ) candidatos
    ORDER BY movimiento_id, log_id
) l
WHERE m.usuario_id IS NULL
  AND m.id = l.movimiento_id;

-- 3) Ajustes manuales: la bitacora (AJUSTE_INVENTARIO) los registra con el nombre del insumo y la misma hora.
UPDATE movimientos_inventario m
SET usuario_id = a.usuario_id
FROM (
    SELECT DISTINCT ON (mv.id) mv.id AS movimiento_id, lg.usuario_id
    FROM movimientos_inventario mv
    JOIN inventario_materia_prima inv ON inv.id = mv.inventario_id
    JOIN materias_primas mp ON mp.id = inv.materia_prima_id
    JOIN logs lg ON lg.mensaje = 'ajuste manual (' || mv.tipo || ') de ' || mp.nombre
                AND abs(extract(epoch FROM (lg.fecha - mv.fecha))) < 5
    JOIN eventos e ON e.id = lg.evento_id AND e.titulo = 'AJUSTE_INVENTARIO'
    WHERE mv.usuario_id IS NULL
      AND COALESCE(mv.motivo, '') NOT LIKE 'Produccion #%'
      AND COALESCE(mv.motivo, '') NOT LIKE 'Compra #%'
      AND COALESCE(mv.motivo, '') NOT LIKE 'Traslado %'
    ORDER BY mv.id, abs(extract(epoch FROM (lg.fecha - mv.fecha))), lg.id
) a
WHERE m.id = a.movimiento_id;
