package ues.edu.sv.panaderia.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.Venta;

import java.util.List;
import java.util.Optional;

public interface VentaRepository extends JpaRepository<Venta, Integer>, JpaSpecificationExecutor<Venta> {

    /** La venta con su fila bloqueada, para cambiarle el estado sin carreras. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM Venta v WHERE v.id = :id")
    Optional<Venta> buscarParaActualizar(@Param("id") Integer id);

    List<Venta> findByUsuarioId(Integer usuarioId);

    List<Venta> findByEstado(String estado);

    List<Venta> findByTipo(String tipo);
    @Query("SELECT DISTINCT v.tipo FROM Venta v")
    List<String> findTipos();
    List<Venta> findByUsuarioIdOrderByFechaDesc(Integer usuarioId);

    List<Venta> findByTipoOrderByFechaDesc(String tipo);
    @Query("""
    SELECT v
    FROM Venta v
    WHERE v.tipo IN :tipos
    ORDER BY v.fecha DESC
""")
    List<Venta> findByTiposOrderByFechaDesc(@Param("tipos") List<String> tipos);

    /** DEF-19: pedidos de la cola de despacho que siguen en curso. */
    List<Venta> findByTipoInAndEstadoNotInOrderByFechaDesc(List<String> tipos, List<String> estados);

    List<Venta> findByTurnoIdAndEstado(Integer turnoId, String estado);

    /** HU-68: todas las ventas de un turno (tambien las anuladas), de la mas reciente a la mas antigua. */
    List<Venta> findByTurnoIdOrderByFechaDesc(Integer turnoId);

    /** Correlativo DTE por tipo (seq_dte_01, seq_dte_03). */
    @Query(value = "SELECT nextval(CAST(:secuencia AS regclass))", nativeQuery = true)
    Long siguienteCorrelativo(@Param("secuencia") String secuencia);

    /** HU-53: ventas desde un momento, para el tablero. */
    List<Venta> findByFechaGreaterThanEqual(java.time.LocalDateTime desde);

    @org.springframework.data.jpa.repository.Query("""
            select v.estado, count(v) from Venta v where v.tipo in ('EN_LINEA', 'ENCARGO') and v.estado in :estados group by v.estado""")
    List<Object[]> contarPedidosPorEstado(@Param("estados") java.util.Collection<String> estados);
}
