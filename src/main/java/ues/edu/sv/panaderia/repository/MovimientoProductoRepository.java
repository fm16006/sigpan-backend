package ues.edu.sv.panaderia.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.MovimientoProducto;

import java.util.List;

public interface MovimientoProductoRepository
        extends JpaRepository<MovimientoProducto, Integer> {

     @Query("SELECT m from MovimientoProducto m where m.inventario.producto.id=:inventarioId")
    List<MovimientoProducto> findByIdProducto(
            Integer inventarioId
    );

    List<MovimientoProducto> findByTipo(
            String tipo
    );

    List<MovimientoProducto> findByInventarioIdOrderByFechaDesc(
            Integer inventarioId
    );


    @Query("""
    SELECT m
    FROM MovimientoProducto m
    WHERE m.inventario.id = :productoId
    ORDER BY m.fecha DESC, m.id DESC
    """)
    List<MovimientoProducto> findLastMovimientoByInventarioId(
            @Param("productoId") Integer productoId,
            Pageable pageable
    );

    List<MovimientoProducto> findBySucursalId(Integer sucursalId);

    List<MovimientoProducto> findByTipoAndSucursalId(String tipo, Integer sucursalId);

    @Query("SELECT m FROM MovimientoProducto m WHERE m.inventario.producto.id = :productoId AND m.sucursal.id = :sucursalId")
    List<MovimientoProducto> findByProductoAndSucursal(
            @Param("productoId") Integer productoId,
            @Param("sucursalId") Integer sucursalId
    );

    /** Ultimo movimiento del producto en cualquier sucursal: da el costo vigente del negocio. */
    @Query("""
    SELECT m
    FROM MovimientoProducto m
    WHERE m.inventario.producto.id = :productoId
    ORDER BY m.fecha DESC, m.id DESC
    """)
    List<MovimientoProducto> findLastMovimientoByProductoId(
            @Param("productoId") Integer productoId,
            Pageable pageable
    );
}
