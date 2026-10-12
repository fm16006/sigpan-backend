package ues.edu.sv.panaderia.repository;


import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.Log;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface LogRepository extends JpaRepository<Log, Long> {

    List<Log> findByEventoId(Long eventoId);
    @Query("""
    SELECT l FROM Log l
    WHERE l.fecha >= :desde
      AND l.fecha < :hasta
    ORDER BY l.fecha DESC
    """)
    List<Log> buscarPorFecha(
            @Param("desde") LocalDate desde,
            @Param("hasta") LocalDate hasta,
            Pageable pageable
    );
}
