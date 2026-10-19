package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.Traslado;

import java.util.List;

public interface TrasladoRepository extends JpaRepository<Traslado, Integer> {

    List<Traslado> findAllByOrderByFechaDescIdDesc();

    /** Traslados que salieron de la sucursal o que llegaron a ella. */
    @Query("""
            SELECT t FROM Traslado t
            WHERE t.sucursalOrigen.id = :sucursalId OR t.sucursalDestino.id = :sucursalId
            ORDER BY t.fecha DESC, t.id DESC
            """)
    List<Traslado> findDeSucursal(@Param("sucursalId") Integer sucursalId);
}
