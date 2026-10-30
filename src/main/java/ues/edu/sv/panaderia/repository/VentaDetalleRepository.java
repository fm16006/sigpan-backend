package ues.edu.sv.panaderia.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;

import java.time.LocalDateTime;
import java.util.List;

public interface VentaDetalleRepository extends JpaRepository<VentaDetalle, Integer> {

    List<VentaDetalle> findByVentaId(Integer ventaId);

    List<VentaDetalle> findByProductoId(Integer productoId);

    /** HU-34: productos activos mas vendidos desde una fecha: [producto_id, nombre, cantidad]. */
    @Query(value = """
            SELECT p.id, p.nombre, SUM(d.cantidad) AS cantidad
            FROM venta_detalle d
            JOIN ventas v ON v.id = d.venta_id
            JOIN productos p ON p.id = d.producto_id
            WHERE v.fecha >= :desde
              AND v.estado NOT IN ('CANCELADO', 'ANULADA')
              AND p.activo
            GROUP BY p.id, p.nombre
            ORDER BY cantidad DESC, p.id
            LIMIT :limite""", nativeQuery = true)
    List<Object[]> masVendidos(@Param("desde") LocalDateTime desde, @Param("limite") int limite);
}