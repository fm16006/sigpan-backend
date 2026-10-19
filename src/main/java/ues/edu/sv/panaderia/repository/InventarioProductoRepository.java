package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;

import java.util.Optional;

public interface InventarioProductoRepository
        extends JpaRepository<InventarioProducto, Integer> {

    Optional<InventarioProducto> findByProductoId(
            Integer ProductoId
    );
}
