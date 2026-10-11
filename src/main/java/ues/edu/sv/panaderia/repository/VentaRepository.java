package ues.edu.sv.panaderia.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Venta;

import java.time.LocalDateTime;
import java.util.List;

public interface VentaRepository extends JpaRepository<Venta, Integer> {

    List<Venta> findByUsuarioId(Integer usuarioId);

    List<Venta> findByEstado(String estado);

    List<Venta> findByTipo(String tipo);

    List<Venta> findByUsuarioIdOrderByFechaDesc(Integer usuarioId);

    List<Venta> findByTipoOrderByFechaDesc(String tipo);

    List<Venta> findByTipoAndFechaBetweenOrderByFechaDesc(
            String tipo, LocalDateTime desde, LocalDateTime hasta);

    List<Venta> findByTipoAndUsuarioIdAndFechaBetweenOrderByFechaDesc(
            String tipo, Integer usuarioId, LocalDateTime desde, LocalDateTime hasta);
}