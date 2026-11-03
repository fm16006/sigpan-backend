package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Usuario;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {

    Optional<Usuario> findByEmail(String email);

    /** HU-68: personal activo con alguno de los roles, para elegir a quien pasarle la caja. */
    List<Usuario> findByActivoTrueAndRolNombreInOrderByNombreAsc(Collection<String> roles);

    long countBySucursalIdAndActivoTrue(Integer sucursalId);
}
