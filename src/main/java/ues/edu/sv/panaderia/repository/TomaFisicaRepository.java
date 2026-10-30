package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.TomaFisica;

import java.util.List;
import java.util.Optional;

public interface TomaFisicaRepository extends JpaRepository<TomaFisica, Integer> {

    Optional<TomaFisica> findFirstByEstado(String estado);

    List<TomaFisica> findAllByOrderByFechaDesc();
}
