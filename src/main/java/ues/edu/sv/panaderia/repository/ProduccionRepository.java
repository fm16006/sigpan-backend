package ues.edu.sv.panaderia.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.Produccion;

import java.util.List;
import java.util.Optional;

public interface ProduccionRepository
        extends JpaRepository<Produccion, Integer> {

    /** La orden con su fila bloqueada (SELECT ... FOR UPDATE), para cambiarle el estado sin carreras. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Produccion p WHERE p.id = :id")
    Optional<Produccion> buscarParaActualizar(@Param("id") Integer id);

    List<Produccion> findByProductoId(Integer productoId);

    List<Produccion> findByEstado(String estado);

    boolean existsByProductoId(Integer productoId);

    boolean existsByFormulaIdAndFormulaVersion(Integer formulaId, Integer formulaVersion);
}
