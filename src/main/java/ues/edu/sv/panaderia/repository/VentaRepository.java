package ues.edu.sv.panaderia.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Venta;

import java.util.List;

public interface VentaRepository extends JpaRepository<Venta, Integer> {

    List<Venta> findByUsuarioId(Integer usuarioId);

    List<Venta> findByEstado(String estado);

    List<Venta> findByTipo(String tipo);
}