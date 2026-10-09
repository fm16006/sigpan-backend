package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Promocion;

import java.time.LocalDate;
import java.util.List;

public interface PromocionRepository extends JpaRepository<Promocion, Integer> {

    List<Promocion> findByActivoTrue();

    List<Promocion> findByFechaInicioLessThanEqualAndFechaFinGreaterThanEqualAndActivoTrue( LocalDate fechaInicio, LocalDate fechaFin);

}