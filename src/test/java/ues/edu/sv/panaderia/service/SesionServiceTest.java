package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import ues.edu.sv.panaderia.config.RegistroProperties;
import ues.edu.sv.panaderia.config.SeguridadProperties;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.CuentaBloqueadaException;
import ues.edu.sv.panaderia.excepcion.NoAutenticadoException;
import ues.edu.sv.panaderia.modelo.dto.request.LoginRequest;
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
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SesionServiceTest {

    private static final String EMAIL = "ana@gmail.com";
    private static final String CLAVE = "clave-correcta";
    private static final String REFRESCO = "refresco";

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private TokenRefrescoRepository tokenRefrescoRepository;

    @Mock
    private JwtEncoder jwtEncoder;

    @Mock
    private LogService logService;

    @Mock
    private RolRepository rolRepository;

    @Mock
    private TokenVerificacionRepository tokenVerificacionRepository;

    private final Clock reloj = Clock.fixed(Instant.parse("2026-10-18T15:00:00Z"), ZoneOffset.UTC);
    private final Instant ahora = reloj.instant();
    private final GeneradorToken generadorToken = new GeneradorToken();
    private final Rol cliente = Rol.builder().id(6).nombre("CLIENTE").build();

    private SeguridadProperties propiedades;

    @BeforeEach
    void preparar() {
        propiedades = new SeguridadProperties();
        propiedades.setJwtSecreto("x".repeat(32));

        lenient().when(jwtEncoder.encode(any())).thenReturn(Jwt.withTokenValue("acceso")
                .header("alg", "HS256").claim("sub", "9")
                .issuedAt(ahora).expiresAt(ahora.plusSeconds(60)).build());
    }

    private SesionService servicio(PasswordEncoder encoder) {
        return new SesionService(usuarioRepository, tokenRefrescoRepository,
                new UsuarioMapper(NoOpPasswordEncoder.getInstance()), encoder,
                jwtEncoder, generadorToken, propiedades, logService, null,
                rolRepository, new RegistroProperties(), tokenVerificacionRepository, reloj);
    }

    private SesionService servicio() {
        return servicio(NoOpPasswordEncoder.getInstance());
    }

    private Usuario usuario() {
        return Usuario.builder().id(9).nombre("Ana").email(EMAIL)
                .password(CLAVE).rol(cliente).activo(true).build();
    }

    private LoginRequest login(String clave) {
        return LoginRequest.builder().email(EMAIL).password(clave).build();
    }

    private void fallar(SesionService service, int veces) {
        for (int i = 0; i < veces; i++) {
            assertThrows(NoAutenticadoException.class, () -> service.iniciar(login("mala")));
        }
    }

    private TokenRefresco registro(Instant ultimaActividad, Usuario usuario) {
        return TokenRefresco.builder()
                .usuario(usuario)
                .tokenHash(generadorToken.hash(REFRESCO))
                .creadoEn(ultimaActividad)
                .expiraEn(Instant.now().plus(Duration.ofDays(7)))
                .ultimaActividad(ultimaActividad)
                .build();
    }

    @Test
    @DisplayName("C-7: una cuenta sin verificar pide confirmar el correo y una desactivada lo dice con su propio mensaje")
    void cuentaInactivaMensajesPropios() {
        Usuario usuario = usuario();
        usuario.setActivo(false);
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
        SesionService service = servicio();

        when(tokenVerificacionRepository.existsByUsuarioAndUsadoEnIsNull(usuario)).thenReturn(true);
        AccesoDenegadoException sinVerificar = assertThrows(AccesoDenegadoException.class,
                () -> service.iniciar(login(CLAVE)));
        assertEquals("Confirma tu correo antes de iniciar sesión.", sinVerificar.getMessage());

        when(tokenVerificacionRepository.existsByUsuarioAndUsadoEnIsNull(usuario)).thenReturn(false);
        AccesoDenegadoException desactivada = assertThrows(AccesoDenegadoException.class,
                () -> service.iniciar(login(CLAVE)));
        assertEquals("Esta cuenta está desactivada. Contacta a la administración.", desactivada.getMessage());
    }

    @Test
    @DisplayName("C-7: la contraseña incorrecta y la sesion invalida se dicen con ortografía correcta")
    void mensajesDeSesionConOrtografia() {
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario()));
        SesionService service = servicio();

        assertEquals("Correo o contraseña incorrectos.", assertThrows(NoAutenticadoException.class,
                () -> service.iniciar(login("mala"))).getMessage());
        assertEquals("La sesión no es válida.", assertThrows(NoAutenticadoException.class,
                () -> service.renovar("desconocido")).getMessage());
    }

    @Test
    @DisplayName("cuatro intentos fallidos no bloquean la cuenta")
    void cuatroFallosNoBloquean() {
        Usuario usuario = usuario();
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
        SesionService service = servicio();

        fallar(service, 4);

        assertEquals(4, usuario.getIntentosFallidos());
        assertNull(usuario.getBloqueadoHasta());
    }

    @Test
    @DisplayName("el quinto intento fallido bloquea la cuenta 15 minutos y responde 423")
    void quintoFalloBloquea() {
        Usuario usuario = usuario();
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
        SesionService service = servicio();
        fallar(service, 4);

        CuentaBloqueadaException ex = assertThrows(CuentaBloqueadaException.class,
                () -> service.iniciar(login("mala")));

        assertEquals(ahora.plus(Duration.ofMinutes(15)), usuario.getBloqueadoHasta());
        assertEquals(0, usuario.getIntentosFallidos());
        assertEquals("Cuenta bloqueada por intentos fallidos. Intenta de nuevo a las 15:15", ex.getMessage());
    }

    @Test
    @DisplayName("con la cuenta bloqueada la contrasena correcta responde 423 sin verificarla")
    void bloqueadaRechazaSinVerificarClave() {
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        Usuario usuario = usuario();
        usuario.setBloqueadoHasta(ahora.plus(Duration.ofMinutes(5)));
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));

        assertThrows(CuentaBloqueadaException.class, () -> servicio(encoder).iniciar(login(CLAVE)));

        verify(encoder, never()).matches(any(), any());
        assertNotNull(usuario.getBloqueadoHasta());
    }

    @Test
    @DisplayName("pasado el bloqueo la contrasena correcta entra y reinicia el contador")
    void pasadoElBloqueoEntra() {
        Usuario usuario = usuario();
        usuario.setBloqueadoHasta(ahora.minus(Duration.ofMinutes(1)));
        usuario.setIntentosFallidos(0);
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));

        servicio().iniciar(login(CLAVE));

        assertNull(usuario.getBloqueadoHasta());
        assertEquals(0, usuario.getIntentosFallidos());
        verify(tokenRefrescoRepository).save(any(TokenRefresco.class));
    }

    @Test
    @DisplayName("un login correcto reinicia el contador de intentos fallidos")
    void loginCorrectoReiniciaContador() {
        Usuario usuario = usuario();
        usuario.setIntentosFallidos(3);
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));

        servicio().iniciar(login(CLAVE));

        assertEquals(0, usuario.getIntentosFallidos());
        assertNull(usuario.getBloqueadoHasta());
    }

    @Test
    @DisplayName("un usuario inexistente recibe el mismo 401 generico")
    void usuarioInexistenteResponde401() {
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThrows(NoAutenticadoException.class, () -> servicio().iniciar(login(CLAVE)));
    }

    @Test
    @DisplayName("renovar dentro de la ventana de inactividad funciona y reinicia la ventana")
    void renovarDentroDeVentana() {
        TokenRefresco anterior = registro(ahora.minus(Duration.ofMinutes(10)), usuario());
        when(tokenRefrescoRepository.findByTokenHash(generadorToken.hash(REFRESCO)))
                .thenReturn(Optional.of(anterior));

        servicio().renovar(REFRESCO);

        assertNotNull(anterior.getRevocadoEn());
        ArgumentCaptor<TokenRefresco> nuevo = ArgumentCaptor.forClass(TokenRefresco.class);
        verify(tokenRefrescoRepository).save(nuevo.capture());
        assertEquals(ahora, nuevo.getValue().getUltimaActividad());
    }

    @Test
    @DisplayName("renovar fuera de la ventana de inactividad responde 401")
    void renovarFueraDeVentana() {
        TokenRefresco anterior = registro(ahora.minus(Duration.ofMinutes(31)), usuario());
        when(tokenRefrescoRepository.findByTokenHash(generadorToken.hash(REFRESCO)))
                .thenReturn(Optional.of(anterior));

        assertThrows(NoAutenticadoException.class, () -> servicio().renovar(REFRESCO));

        verify(tokenRefrescoRepository, never()).save(any());
    }
}
