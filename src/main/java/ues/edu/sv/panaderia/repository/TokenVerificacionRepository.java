package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.TokenVerificacion;
import ues.edu.sv.panaderia.modelo.entity.Usuario;

import java.util.Optional;

public interface TokenVerificacionRepository extends JpaRepository<TokenVerificacion, Integer> {

    Optional<TokenVerificacion> findByTokenHash(String tokenHash);

    /** Para invalidar los anteriores cuando se reenvia el correo. */
    void deleteByUsuario(Usuario usuario);

    boolean existsByUsuarioAndUsadoEnIsNull(Usuario usuario);
}
