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
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.mapper.UsuarioMapper;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.TokenRefrescoRepository;
import ues.edu.sv.panaderia.repository.TokenVerificacionRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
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

    private UsuarioService service;

    private final Rol panadero = Rol.builder().id(1).nombre("PANADERO").build();
    private final Rol administrador = Rol.builder().id(2).nombre("ADMIN").build();

    @BeforeEach
    void preparar() {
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
                new ObjectMapper().findAndRegisterModules()
        );
    }

    @Test
    @DisplayName("Cambiar el rol de un usuario registra CAMBIO_ROL con el rol anterior y el nuevo")
    void cambioDeRolSeRegistra() throws Exception {
        Usuario usuario = Usuario.builder().id(7).nombre("Ana").email("ana@correo.com").rol(panadero).build();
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
        Usuario usuario = Usuario.builder().id(7).nombre("Ana").email("ana@correo.com").rol(panadero).build();
        when(usuarioRepository.findById(7)).thenReturn(Optional.of(usuario));
        when(rolRepository.findById(1)).thenReturn(Optional.of(panadero));
        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        service.actualizar(7, UsuarioUpdateRequest.builder()
                .nombre("Ana M.").email("ana@correo.com").rolId(1).activo(true).build());

        verify(logService, never()).registrarCambio(anyString(), anyString(), any(), any());
    }
}
