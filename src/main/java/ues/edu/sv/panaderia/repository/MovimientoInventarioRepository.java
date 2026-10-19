package ues.edu.sv.panaderia.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.MovimientoInventario;
import java.math.BigDecimal;
import java.util.List;

public interface MovimientoInventarioRepository
        extends JpaRepository<MovimientoInventario, Integer> {

    List<MovimientoInventario> findByInventarioId(
            Integer inventarioId
    );

    List<MovimientoInventario> findByTipo(
            String tipo
    );

    @Query("Select m from MovimientoInventario m where m.inventario.materiaPrima.id=:inventarioId")
    List<MovimientoInventario> findByMateriaPrima(
            Integer inventarioId
    );

    @Query("""
    SELECT m
    FROM MovimientoInventario m
    WHERE m.inventario.id = :inventarioId
    ORDER BY m.fecha DESC, m.id DESC
    """)
    List<MovimientoInventario> findLastMovimientoByInventarioId(
            @Param("inventarioId") Integer inventarioId,
            Pageable pageable
    );

    List<MovimientoInventario> findBySucursalId(Integer sucursalId);

    List<MovimientoInventario> findByTipoAndSucursalId(String tipo, Integer sucursalId);

    @Query("SELECT m FROM MovimientoInventario m WHERE m.inventario.materiaPrima.id = :materiaPrimaId AND m.sucursal.id = :sucursalId")
    List<MovimientoInventario> findByMateriaPrimaAndSucursal(
            @Param("materiaPrimaId") Integer materiaPrimaId,
            @Param("sucursalId") Integer sucursalId
    );

    /** Ultimo movimiento de la materia prima en cualquier sucursal: da el costo vigente del negocio. */
    @Query("""
    SELECT m
    FROM MovimientoInventario m
    WHERE m.inventario.materiaPrima.id = :materiaPrimaId
    ORDER BY m.fecha DESC, m.id DESC
    """)
    List<MovimientoInventario> findLastMovimientoByMateriaPrimaId(
            @Param("materiaPrimaId") Integer materiaPrimaId,
            Pageable pageable
    );

    /** Ultimo movimiento de la materia prima en una sucursal: da el costo vigente ahi. */
    @Query("""
    SELECT m
    FROM MovimientoInventario m
    WHERE m.inventario.materiaPrima.id = :materiaPrimaId AND m.sucursal.id = :sucursalId
    ORDER BY m.fecha DESC, m.id DESC
    """)
    List<MovimientoInventario> findLastMovimientoByMateriaPrimaIdAndSucursalId(
            @Param("materiaPrimaId") Integer materiaPrimaId,
            @Param("sucursalId") Integer sucursalId,
            Pageable pageable
    );
}
