package ues.edu.sv.panaderia.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Log;

import java.util.List;

public interface LogRepository extends JpaRepository<Log, Long> {

    List<Log> findByEventoId(Long eventoId);
}
