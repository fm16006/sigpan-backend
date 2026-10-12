package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import ues.edu.sv.panaderia.config.SeguridadConfig;
import ues.edu.sv.panaderia.config.SeguridadProperties;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.NoAutenticadoException;
import ues.edu.sv.panaderia.modelo.dto.request.LoginRequest;
import ues.edu.sv.panaderia.modelo.dto.response.SesionResponse;
import ues.edu.sv.panaderia.modelo.entity.Evento;
import ues.edu.sv.panaderia.modelo.entity.TokenRefresco;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.mapper.UsuarioMapper;
import ues.edu.sv.panaderia.repository.EventoRepository;
import ues.edu.sv.panaderia.repository.TokenRefrescoRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SesionService {

    public static final String COOKIE_REFRESCO = "refresh_token";
    private static final String RUTA_COOKIE = "/usuarios";
    private static final String CREDENCIALES_INVALIDAS = "Correo o contrasena incorrectos.";

    private final UsuarioRepository usuarioRepository;
    private final TokenRefrescoRepository tokenRefrescoRepository;
    private final UsuarioMapper usuarioMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final GeneradorToken generadorToken;
    private final SeguridadProperties propiedades;
    private  final LogService logService;
    private  final EventoRepository eventoRepository;

    public record SesionEmitida(SesionResponse sesion, ResponseCookie cookie) {}

    @Transactional
    public SesionEmitida iniciar(LoginRequest request) {

        Usuario usuario = usuarioRepository.findByEmail(request.getEmail().trim().toLowerCase())
                .filter(u -> passwordEncoder.matches(request.getPassword(), u.getPassword()))
                .orElseThrow(() -> new NoAutenticadoException(CREDENCIALES_INVALIDAS));

        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new AccesoDenegadoException("Confirma tu correo antes de iniciar sesion.");
        }

        return emitir(usuario);
    }

    @Transactional(noRollbackFor = NoAutenticadoException.class)
    public SesionEmitida renovar(String tokenRefresco) {

        TokenRefresco registro = buscar(tokenRefresco)
                .orElseThrow(() -> new NoAutenticadoException("La sesion no es valida."));

        Usuario usuario = registro.getUsuario();

        if (registro.estaRevocado()) {
            tokenRefrescoRepository.revocarTodos(usuario, Instant.now());
            throw new NoAutenticadoException("La sesion no es valida.");
        }
        if (registro.estaVencido() || !Boolean.TRUE.equals(usuario.getActivo())) {
            throw new NoAutenticadoException("La sesion expiro. Inicia sesion de nuevo.");
        }

        registro.setRevocadoEn(Instant.now());

        return emitir(usuario);
    }

    @Transactional
    public ResponseCookie cerrar(String tokenRefresco) {

        buscar(tokenRefresco)
                .filter(registro -> !registro.estaRevocado())
                .ifPresent(registro -> registro.setRevocadoEn(Instant.now()));

        return cookie("", Duration.ZERO);
    }

    private SesionEmitida emitir(Usuario usuario) {

        Instant ahora = Instant.now();
        Instant expira = ahora.plus(propiedades.getMinutosToken(), ChronoUnit.MINUTES);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("sigpan")
                .subject(usuario.getId().toString())
                .issuedAt(ahora)
                .expiresAt(expira)
                .claim("email", usuario.getEmail())
                .claim(SeguridadConfig.CLAIM_ROL, usuario.getRol().getNombre())
                .build();

        String tokenAcceso = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        String tokenRefresco = generadorToken.generar();
        Duration vigencia = Duration.ofDays(propiedades.getDiasRefresco());

        tokenRefrescoRepository.save(TokenRefresco.builder()
                .usuario(usuario)
                .tokenHash(generadorToken.hash(tokenRefresco))
                .creadoEn(ahora)
                .expiraEn(ahora.plus(vigencia))
                .build());

        SesionResponse sesion = SesionResponse.builder()
                .tokenAcceso(tokenAcceso)
                .tipoToken("Bearer")
                .expiraEn(Duration.between(ahora, expira).toSeconds())
                .usuario(usuarioMapper.toResponse(usuario))
                .build();

        Evento evento = eventoRepository.findByTitulo(TipoEvento.LOGIN.name())
                .orElseThrow(() ->
                        new IllegalArgumentException("Evento LOGIN no encontrado"));

        logService.guardar(usuario, evento, "Inicio de sesión");

        return new SesionEmitida(sesion, cookie(tokenRefresco, vigencia));
    }

    private Optional<TokenRefresco> buscar(String tokenRefresco) {

        if (!StringUtils.hasText(tokenRefresco)) {
            return Optional.empty();
        }
        return tokenRefrescoRepository.findByTokenHash(generadorToken.hash(tokenRefresco));
    }

    private ResponseCookie cookie(String valor, Duration vigencia) {

        return ResponseCookie.from(COOKIE_REFRESCO, valor)
                .httpOnly(true)
                .secure(propiedades.isCookieSegura())
                .sameSite(propiedades.getCookieSameSite())
                .path(RUTA_COOKIE)
                .maxAge(vigencia)
                .build();
    }
}
