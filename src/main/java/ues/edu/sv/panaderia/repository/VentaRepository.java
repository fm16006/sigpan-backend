package ues.edu.sv.panaderia.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.Venta;

import java.util.List;

public interface VentaRepository extends JpaRepository<Venta, Integer>, JpaSpecificationExecutor<Venta> {

    List<Venta> findByUsuarioId(Integer usuarioId);

    List<Venta> findByEstado(String estado);

    List<Venta> findByTipo(String tipo);

    List<Venta> findByUsuarioIdOrderByFechaDesc(Integer usuarioId);

    List<Venta> findByTipoOrderByFechaDesc(String tipo);

    List<Venta> findByTurnoIdAndEstado(Integer turnoId, String estado);

    /** Correlativo DTE por tipo (seq_dte_01, seq_dte_03). */
    @Query(value = "SELECT nextval(CAST(:secuencia AS regclass))", nativeQuery = true)
    Long siguienteCorrelativo(@Param("secuencia") String secuencia);
}