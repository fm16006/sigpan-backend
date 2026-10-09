package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.FormulaDetalle;

import java.util.List;

public interface FormulaDetalleRepository extends JpaRepository<FormulaDetalle, Integer> {

    List<FormulaDetalle> findByFormulaId(Integer formulaId);
    List<FormulaDetalle> findByMateriaPrimaId( Integer materiaPrimaId );
}