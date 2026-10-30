package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.PedidoEstado;

import java.util.List;

public interface PedidoEstadoRepository extends JpaRepository<PedidoEstado, Integer> {

    List<PedidoEstado> findByVentaIdOrderByFechaAscIdAsc( Integer ventaId );
    List<PedidoEstado> findByEstado(String estado);
}
