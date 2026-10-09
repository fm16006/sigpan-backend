package ues.edu.sv.panaderia.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;

import java.util.List;

public interface MateriaPrimaRepository extends JpaRepository<MateriaPrima, Integer> {

    List<MateriaPrima> findByActivoTrue();
    List<MateriaPrima> findByStockLessThanEqualAndActivoTrue( java.math.BigDecimal stock );
}