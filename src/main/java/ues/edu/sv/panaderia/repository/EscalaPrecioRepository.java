package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.EscalaPrecio;

import java.util.List;

public interface EscalaPrecioRepository extends JpaRepository<EscalaPrecio, Integer> {

    List<EscalaPrecio> findByProductoIdOrderByCantidadMinimaAsc(Integer productoId);

    List<EscalaPrecio> findByActivoTrue();
}
