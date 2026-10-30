package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.UnidadMateriaPrima;

import java.util.List;

public interface UnidadMateriaPrimaRepository extends JpaRepository<UnidadMateriaPrima, Integer> {

    List<UnidadMateriaPrima> findByMateriaPrimaIdOrderByNombre(Integer materiaPrimaId);

    boolean existsByMateriaPrimaIdAndNombreIgnoreCase(Integer materiaPrimaId, String nombre);
}
