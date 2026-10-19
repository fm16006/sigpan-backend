package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import ues.edu.sv.panaderia.config.RegistroProperties;
import ues.edu.sv.panaderia.config.SeguridadProperties;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.NoAutenticadoException;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.mapper.UsuarioMapper;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.TokenRefrescoRepository;
import ues.edu.sv.panaderia.repository.TokenVerificacionRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SesionServiceGoogleTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private TokenRefrescoRepository tokenRefrescoRepository;

    @Mock
    private JwtEncoder jwtEncoder;

    @Mock
    private LogService logService;

    @Mock
    private VerificadorGoogle verificadorGoogle;

    @Mock
    private RolRepository rolRepository;

    @Mock
    private TokenVerificacionRepository tokenVerificacionRepository;

    private SesionService service;

    private final Rol cliente = Rol.builder().id(6).nombre("CLIENTE").build();

    @BeforeEach
    void preparar() {
        SeguridadProperties propiedades = new SeguridadProperties();
        propiedades.setJwtSecreto("x".repeat(32));

        service = new SesionService(usuarioRepository, tokenRefrescoRepository,
                new UsuarioMapper(NoOpPasswordEncoder.getInstance()), NoOpPasswordEncoder.getInstance(),
                jwtEncoder, new GeneradorToken(), propiedades, logService, verificadorGoogle,
                rolRepository, new RegistroProperties(), tokenVerificacionRepository,
                Clock.fixed(Instant.parse("2026-10-18T15:00:00Z"), ZoneOffset.UTC));

        lenient().when(jwtEncoder.encode(any())).thenReturn(Jwt.withTokenValue("acceso")
                .header("alg", "HS256").claim("sub", "1").issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60)).build());
        lenient().when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocacion -> {
            Usuario usuario = invocacion.getArgument(0);
            usuario.setId(21);
            return usuario;
        });
    }

    private Jwt google(String email, boolean verificado) {
        return Jwt.withTokenValue("google").header("alg", "RS256")
                .claims(claims -> claims.putAll(Map.of(
                        "sub", "1234", "email", email, "email_verified", verificado, "name", "Ana Lopez")))
                .build();
    }

    private Usuario usuario(boolean activo) {
        return Usuario.builder().id(9).nombre("Ana").email("ana@gmail.com")
                .password("clave-original").rol(cliente).activo(activo).build();
    }

    @Test
    @DisplayName("un correo nuevo crea una cuenta de cliente activa")
    void creaCliente() {
        when(verificadorGoogle.verificar("cred")).thenReturn(google("Ana@Gmail.com", true));
        when(usuarioRepository.findByEmail("ana@gmail.com")).thenReturn(Optional.empty());
        when(rolRepository.findByNombre("CLIENTE")).thenReturn(Optional.of(cliente));

        SesionService.SesionEmitida sesion = service.iniciarConGoogle("cred");

        ArgumentCaptor<Usuario> creado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(creado.capture());
        assertEquals("ana@gmail.com", creado.getValue().getEmail());
        assertEquals("Ana Lopez", creado.getValue().getNombre());
        assertTrue(creado.getValue().getActivo());
        assertEquals("CLIENTE", sesion.sesion().getUsuario().getRol());
    }

    @Test
    @DisplayName("una cuenta existente inicia sesion sin cambiar su clave")
    void cuentaExistente() {
        Usuario existente = usuario(true);
        when(verificadorGoogle.verificar("cred")).thenReturn(google("ana@gmail.com", true));
        when(usuarioRepository.findByEmail("ana@gmail.com")).thenReturn(Optional.of(existente));

        service.iniciarConGoogle("cred");

        assertEquals("clave-original", existente.getPassword());
        verify(rolRepository, never()).findByNombre(any());
    }

    @Test
    @DisplayName("una cuenta pendiente de confirmar se activa y pierde la clave que tenia")
    void activaPendiente() {
        Usuario pendiente = usuario(false);
        when(verificadorGoogle.verificar("cred")).thenReturn(google("ana@gmail.com", true));
        when(usuarioRepository.findByEmail("ana@gmail.com")).thenReturn(Optional.of(pendiente));
        when(tokenVerificacionRepository.existsByUsuarioAndUsadoEnIsNull(pendiente)).thenReturn(true);

        service.iniciarConGoogle("cred");

        assertTrue(pendiente.getActivo());
        assertNotEquals("clave-original", pendiente.getPassword());
        verify(tokenVerificacionRepository).deleteByUsuario(pendiente);
    }

    @Test
    @DisplayName("una cuenta desactivada no entra con Google")
    void rechazaDesactivada() {
        Usuario desactivada = usuario(false);
        when(verificadorGoogle.verificar("cred")).thenReturn(google("ana@gmail.com", true));
        when(usuarioRepository.findByEmail("ana@gmail.com")).thenReturn(Optional.of(desactivada));
        when(tokenVerificacionRepository.existsByUsuarioAndUsadoEnIsNull(desactivada)).thenReturn(false);

        assertThrows(AccesoDenegadoException.class, () -> service.iniciarConGoogle("cred"));
    }

    @Test
    @DisplayName("un correo de Google sin verificar se rechaza")
    void rechazaCorreoNoVerificado() {
        when(verificadorGoogle.verificar("cred")).thenReturn(google("ana@gmail.com", false));

        assertThrows(NoAutenticadoException.class, () -> service.iniciarConGoogle("cred"));
        verify(usuarioRepository, never()).findByEmail(any());
    }
}
