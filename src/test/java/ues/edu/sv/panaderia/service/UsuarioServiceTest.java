package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import ues.edu.sv.panaderia.config.RegistroProperties;
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioCreateRequest;
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioUpdateRequest;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.mapper.UsuarioMapper;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.TokenRefrescoRepository;
import ues.edu.sv.panaderia.repository.TokenVerificacionRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private RolRepository rolRepository;

    @Mock
    private TokenVerificacionRepository tokenVerificacionRepository;

    @Mock
    private TokenRefrescoRepository tokenRefrescoRepository;

    @Mock
    private GeneradorToken generadorToken;

    @Mock
    private EmailService emailService;

    @Mock
    private PlantillaCorreo plantilla;

    @Mock
    private LogService logService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private InventarioSucursalService inventarioSucursalService;

    private UsuarioService service;

    private final Rol panadero = Rol.builder().id(1).nombre("PANADERO").build();
    private final Rol administrador = Rol.builder().id(2).nombre("ADMIN").build();
    private final Rol cliente = Rol.builder().id(3).nombre("CLIENTE").build();
    private final Sucursal principal = Sucursal.builder().id(1).nombre("Principal").codigo("PRI").build();

    @BeforeEach
    void preparar() {
        lenient().when(inventarioSucursalService.principal()).thenReturn(principal);
        service = new UsuarioService(
                usuarioRepository,
                rolRepository,
                new UsuarioMapper(passwordEncoder),
                tokenVerificacionRepository,
                tokenRefrescoRepository,
                generadorToken,
                emailService,
                plantilla,
                new RegistroProperties(),
                logService,
                new ObjectMapper().findAndRegisterModules(),
                inventarioSucursalService
        );
    }

    @Test
    @DisplayName("Cambiar el rol de un usuario registra CAMBIO_ROL con el rol anterior y el nuevo")
    void cambioDeRolSeRegistra() throws Exception {
        Usuario usuario = Usuario.builder().id(7).nombre("Ana").email("ana@correo.com").rol(panadero).sucursal(principal).build();
        when(usuarioRepository.findById(7)).thenReturn(Optional.of(usuario));
        when(rolRepository.findById(2)).thenReturn(Optional.of(administrador));
        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        service.actualizar(7, UsuarioUpdateRequest.builder()
                .nombre("Ana").email("ana@correo.com").rolId(2).activo(true).build());

        verify(logService).registrarCambio(eq("CAMBIO_ROL"), anyString(), eq("PANADERO"), eq("ADMIN"));
    }

    @Test
    @DisplayName("Actualizar un usuario sin cambiar su rol no registra CAMBIO_ROL")
    void sinCambioDeRolNoSeRegistra() throws Exception {
        Usuario usuario = Usuario.builder().id(7).nombre("Ana").email("ana@correo.com").rol(panadero).sucursal(principal).build();
        when(usuarioRepository.findById(7)).thenReturn(Optional.of(usuario));
        when(rolRepository.findById(1)).thenReturn(Optional.of(panadero));
        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        service.actualizar(7, UsuarioUpdateRequest.builder()
                .nombre("Ana M.").email("ana@correo.com").rolId(1).activo(true).build());

        verify(logService, never()).registrarCambio(anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("El personal creado por el administrador sin sucursal queda en la principal")
    void personalNuevoQuedaEnLaPrincipal() throws Exception {
        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.empty());
        when(rolRepository.findById(1)).thenReturn(Optional.of(panadero));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        service.crear(UsuarioCreateRequest.builder().nombre("Ana").email("ana@correo.com")
                .password("secreta123").rolId(1).build(), true);

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(guardado.capture());
        assertEquals(principal, guardado.getValue().getSucursal());
    }

    @Test
    @DisplayName("El personal sin sucursal (cuentas anteriores) queda en la principal al actualizarlo")
    void personalSinSucursalQuedaEnLaPrincipal() throws Exception {
        Usuario usuario = Usuario.builder().id(7).nombre("Ana").email("ana@correo.com").rol(panadero).build();
        when(usuarioRepository.findById(7)).thenReturn(Optional.of(usuario));
        when(rolRepository.findById(1)).thenReturn(Optional.of(panadero));
        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        service.actualizar(7, UsuarioUpdateRequest.builder()
                .nombre("Ana").email("ana@correo.com").rolId(1).activo(true).build());

        assertEquals(principal, usuario.getSucursal());
        verify(logService, never()).registrarCambio(anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("Un cliente no lleva sucursal")
    void clienteSinSucursal() throws Exception {
        Usuario usuario = Usuario.builder().id(7).nombre("Ana").email("ana@correo.com").rol(panadero)
                .sucursal(principal).build();
        when(usuarioRepository.findById(7)).thenReturn(Optional.of(usuario));
        when(rolRepository.findById(3)).thenReturn(Optional.of(cliente));
        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        service.actualizar(7, UsuarioUpdateRequest.builder()
                .nombre("Ana").email("ana@correo.com").rolId(3).activo(true).build());

        assertNull(usuario.getSucursal());
    }
}
