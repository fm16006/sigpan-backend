package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.TokenRefresco;
import ues.edu.sv.panaderia.modelo.entity.Usuario;

import java.time.Instant;
import java.util.Optional;

public interface TokenRefrescoRepository extends JpaRepository<TokenRefresco, Integer> {

    Optional<TokenRefresco> findByTokenHash(String tokenHash);

    @Modifying
    @Query("update TokenRefresco t set t.revocadoEn = :ahora where t.usuario = :usuario and t.revocadoEn is null")
    void revocarTodos(@Param("usuario") Usuario usuario, @Param("ahora") Instant ahora);

    void deleteByUsuario(Usuario usuario);
}
