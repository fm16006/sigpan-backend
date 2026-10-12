package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ues.edu.sv.panaderia.modelo.entity.MovimientoInventario;
import ues.edu.sv.panaderia.modelo.entity.MovimientoProducto;

import java.util.List;

public interface MovimientoProductoRepository
        extends JpaRepository<MovimientoProducto, Integer> {

     @Query("SELECT m from MovimientoProducto m where m.inventario.producto.id=:inventarioId")
    List<MovimientoProducto> findByIdProducto(
            Integer inventarioId
    );

    List<MovimientoProducto> findByTipo(
            String tipo
    );

    List<MovimientoProducto> findByInventarioIdOrderByFechaDesc(
            Integer inventarioId
    );
}
