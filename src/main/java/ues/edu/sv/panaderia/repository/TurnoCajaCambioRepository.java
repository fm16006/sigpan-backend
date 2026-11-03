package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.TurnoCajaCambio;

import java.util.List;

public interface TurnoCajaCambioRepository extends JpaRepository<TurnoCajaCambio, Integer> {

    List<TurnoCajaCambio> findByTurnoIdOrderByFechaAsc(Integer turnoId);
}
