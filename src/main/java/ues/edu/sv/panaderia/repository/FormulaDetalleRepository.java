package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.FormulaDetalle;

import java.util.List;

public interface FormulaDetalleRepository extends JpaRepository<FormulaDetalle, Integer> {

    @Query("SELECT d FROM FormulaDetalle d WHERE d.formula.id = :formulaId")
    List<FormulaDetalle> findByFormulaId(@Param("formulaId") Integer formulaId);
    List<FormulaDetalle> findByMateriaPrimaId( Integer materiaPrimaId );

    boolean existsByFormulaIdAndMateriaPrimaIdAndIdNot(Integer formulaId, Integer materiaPrimaId, Integer id);
}