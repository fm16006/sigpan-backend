package ues.edu.sv.panaderia.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;

import java.util.List;
import java.util.Optional;

public interface InventarioProductoRepository
        extends JpaRepository<InventarioProducto, Integer> {

    Optional<InventarioProducto> findByProductoIdAndSucursalId(Integer productoId, Integer sucursalId);

    /** Con bloqueo pesimista de escritura: lo usan los traslados para validar y mover sin carreras. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM InventarioProducto i WHERE i.producto.id = :productoId AND i.sucursal.id = :sucursalId")
    Optional<InventarioProducto> bloquearPorProductoYSucursal(
            @Param("productoId") Integer productoId, @Param("sucursalId") Integer sucursalId);

    List<InventarioProducto> findByProductoIdOrderBySucursalIdAsc(Integer productoId);

    List<InventarioProducto> findBySucursalId(Integer sucursalId);

    Optional<InventarioProducto> findFirstByProductoIdOrderBySucursalIdAsc(Integer productoId);

    /**
     * Compatibilidad con codigo anterior a HU-61: el inventario de la sucursal mas antigua (la principal).
     * El codigo nuevo debe usar {@link #findByProductoIdAndSucursalId}.
     */
    default Optional<InventarioProducto> findByProductoId(Integer productoId) {
        return findFirstByProductoIdOrderBySucursalIdAsc(productoId);
    }

    /** Abre (en cero) el inventario del producto en la sucursal; no hace nada si ya existe. */
    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query(value = """
            INSERT INTO inventario_producto (producto_id, sucursal_id, cantidad, fecha_actualizacion)
            VALUES (:productoId, :sucursalId, 0, now())
            ON CONFLICT (producto_id, sucursal_id) DO NOTHING
            """, nativeQuery = true)
    int abrir(@Param("productoId") Integer productoId, @Param("sucursalId") Integer sucursalId);

    /** Abre el inventario, en cero, de todos los productos que aun no lo tienen en la sucursal. */
    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query(value = """
            INSERT INTO inventario_producto (producto_id, sucursal_id, cantidad, fecha_actualizacion)
            SELECT p.id, :sucursalId, 0, now() FROM productos p
            ON CONFLICT (producto_id, sucursal_id) DO NOTHING
            """, nativeQuery = true)
    int abrirTodos(@Param("sucursalId") Integer sucursalId);
}
