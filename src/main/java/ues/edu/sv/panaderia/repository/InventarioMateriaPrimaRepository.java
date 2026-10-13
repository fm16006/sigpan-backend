package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;

import java.math.BigDecimal;
import java.util.Optional;

public interface InventarioMateriaPrimaRepository
        extends JpaRepository<InventarioMateriaPrima, Integer> {

    Optional<InventarioMateriaPrima> findByMateriaPrimaId(
            Integer materiaPrimaId
    );


}
