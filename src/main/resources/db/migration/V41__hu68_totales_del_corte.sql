-- HU-68 / DEF-17: los totales de un turno cerrado se guardan al cerrar. Antes se recalculaban con las ventas
-- COMPLETADA de hoy, asi que anular despues una venta del turno cambiaba el corte pero no su efectivo esperado
-- ni su diferencia.
ALTER TABLE turnos_caja
    ADD COLUMN IF NOT EXISTS cantidad_ventas INTEGER,
    ADD COLUMN IF NOT EXISTS total_ventas    NUMERIC(10, 2),
    ADD COLUMN IF NOT EXISTS efectivo_ventas NUMERIC(10, 2),
    ADD COLUMN IF NOT EXISTS tarjeta_ventas  NUMERIC(10, 2);

-- Turnos ya cerrados: se congelan con las ventas que hoy siguen completadas (lo mas cercano que queda).
-- El efectivo neto es lo recibido menos el cambio, igual que VentaService.efectivoNeto.
UPDATE turnos_caja t
SET cantidad_ventas = s.cantidad,
    total_ventas    = s.total,
    efectivo_ventas = s.efectivo,
    tarjeta_ventas  = s.tarjeta
FROM (SELECT tc.id,
             COUNT(v.id)                                                                 AS cantidad,
             COALESCE(SUM(v.total), 0)                                                   AS total,
             COALESCE(SUM(COALESCE(v.efectivo_recibido, 0) - COALESCE(v.cambio, 0)), 0) AS efectivo,
             COALESCE(SUM(COALESCE(v.monto_tarjeta, 0)), 0)                              AS tarjeta
      FROM turnos_caja tc
               LEFT JOIN ventas v ON v.turno_id = tc.id AND v.estado = 'COMPLETADA'
      WHERE tc.estado = 'CERRADO'
      GROUP BY tc.id) s
WHERE t.id = s.id
  AND t.cantidad_ventas IS NULL;

-- Consulta de cortes anteriores por caja o por cajero, de lo mas reciente a lo mas antiguo.
CREATE INDEX IF NOT EXISTS ix_turnos_caja_caja_apertura ON turnos_caja (caja_id, apertura DESC);
CREATE INDEX IF NOT EXISTS ix_turnos_caja_usuario_apertura ON turnos_caja (usuario_id, apertura DESC);
