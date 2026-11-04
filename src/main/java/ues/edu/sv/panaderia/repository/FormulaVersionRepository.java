package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.FormulaVersion;

import java.util.List;
import java.util.Optional;

public interface FormulaVersionRepository extends JpaRepository<FormulaVersion, Integer> {

    List<FormulaVersion> findByFormulaIdOrderByVersionDesc(Integer formulaId);

    Optional<FormulaVersion> findFirstByFormulaIdOrderByVersionDesc(Integer formulaId);

    Optional<FormulaVersion> findByFormulaIdAndVersion(Integer formulaId, Integer version);
}
