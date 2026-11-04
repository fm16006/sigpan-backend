package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ues.edu.sv.panaderia.modelo.entity.TurnoCaja;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TurnoCajaRepository extends JpaRepository<TurnoCaja, Integer>, JpaSpecificationExecutor<TurnoCaja> {

    Optional<TurnoCaja> findFirstByUsuarioIdAndEstado(Integer usuarioId, String estado);

    Optional<TurnoCaja> findFirstByCajaIdAndEstado(Integer cajaId, String estado);

    List<TurnoCaja> findByAperturaBetweenOrderByAperturaDesc(LocalDateTime desde, LocalDateTime hasta);

    List<TurnoCaja> findByUsuarioIdAndAperturaBetweenOrderByAperturaDesc(
            Integer usuarioId, LocalDateTime desde, LocalDateTime hasta);
}
