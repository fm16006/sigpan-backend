package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.ComboDetalle;

import java.util.List;

public interface ComboDetalleRepository extends JpaRepository<ComboDetalle, Integer> {

    List<ComboDetalle> findByComboId(Integer comboId);

    List<ComboDetalle> findByProductoId(Integer productoId);

    List<ComboDetalle> findByComboActivoTrue();

    boolean existsByComboIdAndProductoIdAndIdNot(Integer comboId, Integer productoId, Integer id);
}
