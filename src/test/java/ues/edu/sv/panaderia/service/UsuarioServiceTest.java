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
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioUpdateRequest;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.mapper.UsuarioMapper;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.TokenRefrescoRepository;
import ues.edu.sv.panaderia.repository.TokenVerificacionRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
    private SucursalRepository sucursalRepository;

    private UsuarioService service;

    private final Rol panadero = Rol.builder().id(1).nombre("PANADERO").build();
    private final Rol administrador = Rol.builder().id(2).nombre("ADMIN").build();
    private final Rol cliente = Rol.builder().id(3).nombre("CLIENTE").build();
    private final Sucursal principal = Sucursal.builder().id(1).nombre("Principal").codigo("PRI").build();
    private final Sucursal norte = Sucursal.builder().id(2).nombre("Norte").codigo("NOR").build();

    @BeforeEach
    void preparar() {
        lenient().when(sucursalRepository.findById(1)).thenReturn(Optional.of(principal));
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
                sucursalRepository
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
                .nombre("Ana").email("ana@correo.com").rolId(2).sucursalId(1).activo(true).build());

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
                .nombre("Ana M.").email("ana@correo.com").rolId(1).sucursalId(1).activo(true).build());

        verify(logService, never()).registrarCambio(anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("Cambiar la sucursal de un usuario registra el nombre anterior y el nuevo")
    void cambioDeSucursalSeRegistra() throws Exception {
        Usuario usuario = Usuario.builder().id(7).nombre("Ana").email("ana@correo.com").rol(panadero)
                .sucursal(principal).build();
        when(usuarioRepository.findById(7)).thenReturn(Optional.of(usuario));
        when(rolRepository.findById(1)).thenReturn(Optional.of(panadero));
        when(sucursalRepository.findById(2)).thenReturn(Optional.of(norte));
        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        UsuarioResponse respuesta = service.actualizar(7, UsuarioUpdateRequest.builder()
                .nombre("Ana").email("ana@correo.com").rolId(1).sucursalId(2).activo(true).build());

        assertEquals(2, respuesta.getSucursalId());
        verify(logService).registrarCambio(eq("ACTUALIZACION_INFORMACION"), anyString(),
                eq("Principal"), eq("Norte"));
    }

    @Test
    @DisplayName("El personal necesita sucursal al actualizar")
    void personalSinSucursalSeRechaza() throws Exception {
        Usuario usuario = Usuario.builder().id(7).nombre("Ana").email("ana@correo.com").rol(panadero)
                .sucursal(principal).build();
        when(usuarioRepository.findById(7)).thenReturn(Optional.of(usuario));
        when(rolRepository.findById(1)).thenReturn(Optional.of(panadero));
        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.empty());

        assertThrows(SolicitudInvalidaException.class, () -> service.actualizar(7, UsuarioUpdateRequest.builder()
                .nombre("Ana").email("ana@correo.com").rolId(1).activo(true).build()));
    }

    @Test
    @DisplayName("Un cliente no lleva sucursal aunque se envie una")
    void clienteSinSucursal() throws Exception {
        Usuario usuario = Usuario.builder().id(7).nombre("Ana").email("ana@correo.com").rol(panadero)
                .sucursal(principal).build();
        when(usuarioRepository.findById(7)).thenReturn(Optional.of(usuario));
        when(rolRepository.findById(3)).thenReturn(Optional.of(cliente));
        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        UsuarioResponse respuesta = service.actualizar(7, UsuarioUpdateRequest.builder()
                .nombre("Ana").email("ana@correo.com").rolId(3).sucursalId(1).activo(true).build());

        assertNull(respuesta.getSucursalId());
    }

    @Test
    @DisplayName("No se asigna una sucursal desactivada a otro usuario")
    void sucursalInactivaSeRechaza() throws Exception {
        norte.setActivo(false);
        Usuario usuario = Usuario.builder().id(7).nombre("Ana").email("ana@correo.com").rol(panadero)
                .sucursal(principal).build();
        when(usuarioRepository.findById(7)).thenReturn(Optional.of(usuario));
        when(rolRepository.findById(1)).thenReturn(Optional.of(panadero));
        when(sucursalRepository.findById(2)).thenReturn(Optional.of(norte));
        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.empty());

        assertThrows(SolicitudInvalidaException.class, () -> service.actualizar(7, UsuarioUpdateRequest.builder()
                .nombre("Ana").email("ana@correo.com").rolId(1).sucursalId(2).activo(true).build()));
    }
}
