package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Liquidacion;

import java.util.List;
import java.util.Optional;

public interface LiquidacionRepository extends JpaRepository<Liquidacion, Integer> {

    List<Liquidacion> findByActivoTrue();

    Optional<Liquidacion> findFirstByProductoIdAndActivoTrue(Integer productoId);
}
