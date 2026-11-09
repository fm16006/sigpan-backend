package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import ues.edu.sv.panaderia.config.RegistroProperties;
import ues.edu.sv.panaderia.config.SeguridadConfig;
import ues.edu.sv.panaderia.config.SeguridadProperties;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.CuentaBloqueadaException;
import ues.edu.sv.panaderia.excepcion.NoAutenticadoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.dto.request.LoginRequest;
import ues.edu.sv.panaderia.modelo.dto.response.SesionResponse;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.TokenRefresco;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.mapper.UsuarioMapper;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.TokenRefrescoRepository;
import ues.edu.sv.panaderia.repository.TokenVerificacionRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SesionService {

    public static final String COOKIE_REFRESCO = "refresh_token";
    private static final String RUTA_COOKIE = "/usuarios";
    private static final String CREDENCIALES_INVALIDAS = "Correo o contraseña incorrectos.";
    private static final String CUENTA_DESACTIVADA = "Esta cuenta está desactivada. Contacta a la administración.";

    private final UsuarioRepository usuarioRepository;
    private final TokenRefrescoRepository tokenRefrescoRepository;
    private final UsuarioMapper usuarioMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final GeneradorToken generadorToken;
    private final SeguridadProperties propiedades;
    private  final LogService logService;
    private final VerificadorGoogle verificadorGoogle;
    private final RolRepository rolRepository;
    private final RegistroProperties registroProperties;
    private final TokenVerificacionRepository tokenVerificacionRepository;
    private final Clock reloj;

    public record SesionEmitida(SesionResponse sesion, ResponseCookie cookie) {}

    @Transactional(noRollbackFor = {NoAutenticadoException.class, CuentaBloqueadaException.class})
    public SesionEmitida iniciar(LoginRequest request) {

        Usuario usuario = usuarioRepository.findByEmail(request.getEmail().trim().toLowerCase())
                .orElseThrow(() -> new NoAutenticadoException(CREDENCIALES_INVALIDAS));

        Instant ahora = reloj.instant();
        if (usuario.getBloqueadoHasta() != null && usuario.getBloqueadoHasta().isAfter(ahora)) {
            throw cuentaBloqueada(usuario.getBloqueadoHasta());
        }

        if (!passwordEncoder.matches(request.getPassword(), usuario.getPassword())) {
            registrarIntentoFallido(usuario, ahora);
            throw new NoAutenticadoException(CREDENCIALES_INVALIDAS);
        }

        usuario.setIntentosFallidos(0);
        usuario.setBloqueadoHasta(null);

        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            // Sin verificar (aun tiene su token pendiente) o desactivada por la administracion: no es el mismo aviso.
            throw new AccesoDenegadoException(tokenVerificacionRepository.existsByUsuarioAndUsadoEnIsNull(usuario)
                    ? "Confirma tu correo antes de iniciar sesión."
                    : CUENTA_DESACTIVADA);
        }

        return emitir(usuario);
    }

    @Transactional
    public SesionEmitida iniciarConGoogle(String credencial) {

        Jwt google = verificadorGoogle.verificar(credencial);

        String email = google.getClaimAsString("email");
        if (!StringUtils.hasText(email) || !Boolean.TRUE.equals(google.getClaimAsBoolean("email_verified"))) {
            throw new NoAutenticadoException("Tu cuenta de Google no tiene un correo verificado.");
        }
        email = email.trim().toLowerCase();

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseGet(() -> registrarConGoogle(google));

        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            if (!tokenVerificacionRepository.existsByUsuarioAndUsadoEnIsNull(usuario)) {
                throw new AccesoDenegadoException(CUENTA_DESACTIVADA);
            }
            tokenVerificacionRepository.deleteByUsuario(usuario);
            usuario.setPassword(passwordEncoder.encode(generadorToken.generar()));
            usuario.setActivo(true);
        }

        return emitir(usuario);
    }

    @Transactional(noRollbackFor = NoAutenticadoException.class)
    public SesionEmitida renovar(String tokenRefresco) {

        TokenRefresco registro = buscar(tokenRefresco)
                .orElseThrow(() -> new NoAutenticadoException("La sesión no es válida."));

        Usuario usuario = registro.getUsuario();
        Instant ahora = reloj.instant();

        if (registro.estaRevocado()) {
            tokenRefrescoRepository.revocarTodos(usuario, ahora);
            throw new NoAutenticadoException("La sesión no es válida.");
        }
        if (registro.estaVencido() || !Boolean.TRUE.equals(usuario.getActivo())) {
            throw new NoAutenticadoException("La sesión expiró. Inicia sesión de nuevo.");
        }
        Instant limiteInactividad = registro.getUltimaActividad()
                .plus(propiedades.getMinutosInactividad(), ChronoUnit.MINUTES);
        if (ahora.isAfter(limiteInactividad)) {
            throw new NoAutenticadoException("La sesión expiró por inactividad. Inicia sesión de nuevo.");
        }

        registro.setRevocadoEn(ahora);

        return emitir(usuario);
    }

    @Transactional
    public ResponseCookie cerrar(String tokenRefresco) {

        buscar(tokenRefresco)
                .filter(registro -> !registro.estaRevocado())
                .ifPresent(registro -> registro.setRevocadoEn(reloj.instant()));

        return cookie("", Duration.ZERO);
    }

    /** Comprueba la clave de un autorizador con el mismo contador y bloqueo del inicio de sesion. */
    @Transactional(noRollbackFor = CuentaBloqueadaException.class)
    public boolean claveCorrecta(Usuario usuario, String clave) {

        Instant ahora = reloj.instant();
        if (usuario.getBloqueadoHasta() != null && usuario.getBloqueadoHasta().isAfter(ahora)) {
            throw cuentaBloqueada(usuario.getBloqueadoHasta());
        }
        if (!passwordEncoder.matches(clave, usuario.getPassword())) {
            registrarIntentoFallido(usuario, ahora);
            return false;
        }
        usuario.setIntentosFallidos(0);
        usuario.setBloqueadoHasta(null);
        return true;
    }

    private void registrarIntentoFallido(Usuario usuario, Instant ahora) {

        int intentos = usuario.getIntentosFallidos() + 1;
        if (intentos < propiedades.getIntentosMaximos()) {
            usuario.setIntentosFallidos(intentos);
            return;
        }

        Instant hasta = ahora.plus(propiedades.getMinutosBloqueo(), ChronoUnit.MINUTES);
        usuario.setIntentosFallidos(0);
        usuario.setBloqueadoHasta(hasta);
        throw cuentaBloqueada(hasta);
    }

    private CuentaBloqueadaException cuentaBloqueada(Instant hasta) {

        String hora = DateTimeFormatter.ofPattern("HH:mm").format(hasta.atZone(reloj.getZone()));
        return new CuentaBloqueadaException(
                "Cuenta bloqueada por intentos fallidos. Intenta de nuevo a las " + hora);
    }

    private SesionEmitida emitir(Usuario usuario) {

        Instant ahora = reloj.instant();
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
                .ultimaActividad(ahora)
                .build());

        SesionResponse sesion = SesionResponse.builder()
                .tokenAcceso(tokenAcceso)
                .tipoToken("Bearer")
                .expiraEn(Duration.between(ahora, expira).toSeconds())
                .usuario(usuarioMapper.toResponse(usuario))
                .build();

        logService.guardarComo(usuario, TipoEvento.LOGIN.name(), "Inicio de sesión", null);

        return new SesionEmitida(sesion, cookie(tokenRefresco, vigencia));
    }

    private Usuario registrarConGoogle(Jwt google) {

        Rol rol = rolRepository.findByNombre(registroProperties.getRolPorDefecto())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe el rol '" + registroProperties.getRolPorDefecto() + "'."));

        String email = google.getClaimAsString("email").trim().toLowerCase();
        String nombre = StringUtils.hasText(google.getClaimAsString("name"))
                ? google.getClaimAsString("name").trim()
                : email;

        Usuario usuario = usuarioRepository.save(Usuario.builder()
                .nombre(nombre.length() > 150 ? nombre.substring(0, 150) : nombre)
                .email(email)
                .password(passwordEncoder.encode(generadorToken.generar()))
                .rol(rol)
                .activo(true)
                .build());

        logService.guardarComo(usuario, TipoEvento.CREAR_CUENTA.name(), "Registro de cliente con Google", null);
        return usuario;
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
