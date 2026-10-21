package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;

import java.util.List;
import java.util.Optional;

public interface InventarioMateriaPrimaRepository
        extends JpaRepository<InventarioMateriaPrima, Integer> {

    Optional<InventarioMateriaPrima> findByMateriaPrimaIdAndSucursalId(Integer materiaPrimaId, Integer sucursalId);

    List<InventarioMateriaPrima> findBySucursalId(Integer sucursalId);

    Optional<InventarioMateriaPrima> findFirstByMateriaPrimaIdOrderBySucursalIdAsc(Integer materiaPrimaId);

    /**
     * Compatibilidad con codigo anterior a HU-61: el inventario de la sucursal mas antigua (la principal).
     * El codigo nuevo debe usar {@link #findByMateriaPrimaIdAndSucursalId}.
     */
    default Optional<InventarioMateriaPrima> findByMateriaPrimaId(Integer materiaPrimaId) {
        return findFirstByMateriaPrimaIdOrderBySucursalIdAsc(materiaPrimaId);
    }

    /** Abre (en cero) el inventario de la materia prima en la sucursal; no hace nada si ya existe. */
    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query(value = """
            INSERT INTO inventario_materia_prima (materia_prima_id, sucursal_id, cantidad, fecha_actualizacion)
            VALUES (:materiaPrimaId, :sucursalId, 0, now())
            ON CONFLICT (materia_prima_id, sucursal_id) DO NOTHING
            """, nativeQuery = true)
    int abrir(@Param("materiaPrimaId") Integer materiaPrimaId, @Param("sucursalId") Integer sucursalId);

    /** Abre el inventario, en cero, de todas las materias primas que aun no lo tienen en la sucursal. */
    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query(value = """
            INSERT INTO inventario_materia_prima (materia_prima_id, sucursal_id, cantidad, fecha_actualizacion)
            SELECT m.id, :sucursalId, 0, now() FROM materias_primas m
            ON CONFLICT (materia_prima_id, sucursal_id) DO NOTHING
            """, nativeQuery = true)
    int abrirTodas(@Param("sucursalId") Integer sucursalId);
}
