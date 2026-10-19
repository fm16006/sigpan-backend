package ues.edu.sv.panaderia.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Usuario;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {

    Optional<Usuario> findByEmail(String email);

    List<Usuario> findBySucursalIdOrderByNombreAsc(Integer sucursalId);

    long countBySucursalIdAndActivoTrue(Integer sucursalId);
}
