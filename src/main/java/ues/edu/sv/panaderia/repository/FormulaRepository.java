package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Formula;

import java.util.List;
import java.util.Optional;

public interface FormulaRepository extends JpaRepository<Formula, Integer> {

    Optional<Formula> findByProductoId(Integer productoId);

    List<Formula> findByActivoTrue();
}
