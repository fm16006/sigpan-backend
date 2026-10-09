package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.MovimientoInventario;

import java.util.List;

public interface MovimientoInventarioRepository
        extends JpaRepository<MovimientoInventario, Integer> {

    List<MovimientoInventario> findByInventarioId(
            Integer inventarioId
    );

    List<MovimientoInventario> findByTipo(
            String tipo
    );

    List<MovimientoInventario> findByInventarioIdOrderByFechaDesc(
            Integer inventarioId
    );
}
