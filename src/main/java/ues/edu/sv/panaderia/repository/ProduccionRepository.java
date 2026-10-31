package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Produccion;

import java.util.List;

public interface ProduccionRepository
        extends JpaRepository<Produccion, Integer> {

    List<Produccion> findByProductoId(Integer productoId);

    List<Produccion> findByEstado(String estado);

    boolean existsByProductoId(Integer productoId);

    boolean existsByFormulaIdAndFormulaVersion(Integer formulaId, Integer formulaVersion);
}
