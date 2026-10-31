package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.DireccionCliente;

import java.util.List;
import java.util.Optional;

public interface DireccionClienteRepository extends JpaRepository<DireccionCliente, Integer> {

    List<DireccionCliente> findByUsuarioIdOrderByPredeterminadaDescAliasAsc(Integer usuarioId);

    Optional<DireccionCliente> findByIdAndUsuarioId(Integer id, Integer usuarioId);

    long countByUsuarioId(Integer usuarioId);
}
