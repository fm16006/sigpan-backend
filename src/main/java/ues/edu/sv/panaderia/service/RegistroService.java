package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.RegistroProperties;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroRequest;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.mapper.UsuarioMapper;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Registro publico de clientes con confirmacion por correo. */
@Service
@RequiredArgsConstructor
public class RegistroService {

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final UsuarioMapper usuarioMapper;
    private final PasswordEncoder passwordEncoder;
    private final VerificacionService verificacionService;
    private final EmailService emailService;
    private final PlantillaCorreo plantilla;
    private final RegistroProperties propiedades;

    /** El enlace apunta a esta API y no al frontend, para que funcione por si solo. */
    @Value("${app.url-publica}")
    private String urlPublica;

    @Transactional
    public UsuarioResponse registrar(RegistroRequest request) {
        String email = request.getEmail().trim().toLowerCase();

        if (usuarioRepository.findByEmail(email).isPresent()) {
            throw new ConflictoException("Ya existe una cuenta con este correo.");
        }

        Rol rol = rolRepository.findByNombre(propiedades.getRolPorDefecto())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe el rol '" + propiedades.getRolPorDefecto() + "'."));

        // La cuenta nace inactiva: se habilita al confirmar el correo.
        Usuario usuario = usuarioRepository.save(Usuario.builder()
                .nombre(request.getNombre().trim())
                .email(email)
                .password(passwordEncoder.encode(request.getPassword()))
                .telefono(request.getTelefono())
                .rol(rol)
                .activo(false)
                .build());

        enviarCorreoVerificacion(usuario);

        return usuarioMapper.toResponse(usuario);
    }

    @Transactional
    public void reenviar(String email) {
        Usuario usuario = usuarioRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new RecursoNoEncontradoException("No encontramos esa cuenta."));

        if (Boolean.TRUE.equals(usuario.getActivo())) {
            throw new SolicitudInvalidaException("Esta cuenta ya esta confirmada.");
        }

        enviarCorreoVerificacion(usuario);
    }

    private void enviarCorreoVerificacion(Usuario usuario) {
        String token = verificacionService.generarPara(usuario);
        String enlace = urlPublica + "/auth/verificar?token="
                + URLEncoder.encode(token, StandardCharsets.UTF_8);

        emailService.enviar(
                usuario.getEmail(),
                "Confirma tu cuenta en Panaderia SigPan",
                plantilla.verificacionCuenta(usuario.getNombre(), enlace)
        );
    }
}
