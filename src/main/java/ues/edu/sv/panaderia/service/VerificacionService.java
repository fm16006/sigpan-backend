package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.RegistroProperties;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.entity.TokenVerificacion;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.TokenVerificacionRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;

/** Genera y valida los tokens de confirmacion de correo. */
@Service
@RequiredArgsConstructor
public class VerificacionService {

    private static final SecureRandom ALEATORIO = new SecureRandom();
    private static final int BYTES_TOKEN = 32;

    private final TokenVerificacionRepository tokenRepository;
    private final UsuarioRepository usuarioRepository;
    private final RegistroProperties propiedades;

    /**
     * Crea el token y devuelve el valor en claro, que solo viaja en el correo.
     * En la base queda unicamente su hash.
     */
    @Transactional
    public String generarPara(Usuario usuario) {
        tokenRepository.deleteByUsuario(usuario);

        byte[] bytes = new byte[BYTES_TOKEN];
        ALEATORIO.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        tokenRepository.save(TokenVerificacion.builder()
                .usuario(usuario)
                .tokenHash(hash(token))
                .expiraEn(Instant.now().plus(propiedades.getHorasVigenciaToken(), ChronoUnit.HOURS))
                .build());

        return token;
    }

    /** Activa la cuenta. El token queda marcado como usado para que no sirva dos veces. */
    @Transactional
    public Usuario confirmar(String token) {
        TokenVerificacion registro = tokenRepository.findByTokenHash(hash(token))
                .orElseThrow(() -> new SolicitudInvalidaException("El enlace no es valido."));

        if (registro.yaSeUso()) {
            throw new SolicitudInvalidaException("Este enlace ya fue utilizado.");
        }
        if (registro.estaVencido()) {
            throw new SolicitudInvalidaException("El enlace vencio. Solicita uno nuevo.");
        }

        registro.setUsadoEn(Instant.now());
        tokenRepository.save(registro);

        Usuario usuario = registro.getUsuario();
        usuario.setActivo(true);
        return usuarioRepository.save(usuario);
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }
}
