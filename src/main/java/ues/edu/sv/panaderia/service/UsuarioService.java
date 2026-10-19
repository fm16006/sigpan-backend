package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.RegistroProperties;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioCreateRequest;
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioUpdateRequest;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.modelo.mapper.UsuarioMapper;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.TokenVerificacion;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import ues.edu.sv.panaderia.repository.TokenRefrescoRepository;
import ues.edu.sv.panaderia.repository.TokenVerificacionRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final UsuarioMapper usuarioMapper;
    private final TokenVerificacionRepository tokenVerificacionRepository;
    private final TokenRefrescoRepository tokenRefrescoRepository;
    private final GeneradorToken generadorToken;
    private final EmailService emailService;
    private final PlantillaCorreo plantilla;
    private final RegistroProperties registroProperties;
    private  final LogService logService;
    private final ObjectMapper objectMapper;
    private final SucursalRepository sucursalRepository;

    @Value("${app.url-publica}")
    private String urlPublica;


    // =========================
    // CREAR USUARIO
    // =========================

    @Transactional
    public UsuarioResponse crear(UsuarioCreateRequest request, boolean creadoPorAdmin) throws JsonProcessingException {

        String email = normalizar(request.getEmail());
        request.setEmail(email);
        request.setNombre(request.getNombre().trim());

        if (usuarioRepository.findByEmail(email).isPresent()) {
            throw new ConflictoException("Ya existe una cuenta con este correo.");
        }

        Rol rol = creadoPorAdmin && request.getRolId() != null
                ? rolRepository.findById(request.getRolId())
                        .orElseThrow(() -> new RecursoNoEncontradoException("El rol no existe."))
                : rolPorDefecto();

        Sucursal sucursal = creadoPorAdmin ? sucursalDelPersonal(rol, request.getSucursalId(), null) : null;

        Usuario usuario = usuarioMapper.toEntity(request, rol, sucursal);
        usuario.setActivo(creadoPorAdmin);

        usuario = usuarioRepository.save(usuario);

        if (!creadoPorAdmin) {
            enviarCorreoVerificacion(usuario);
        }
        String valor = objectMapper.writeValueAsString(usuarioMapper.toResponse(usuario));
        if (creadoPorAdmin) {
            logService.guardar(TipoEvento.CREAR_CUENTA.name(), "Se creo un nuevo usuario", valor);
        } else {
            logService.guardarComo(usuario, TipoEvento.CREAR_CUENTA.name(), "Registro de cliente", valor);
        }
        return usuarioMapper.toResponse(usuario);
    }

    @Transactional
    public void verificar(String token) {

        TokenVerificacion registro = tokenVerificacionRepository
                .findByTokenHash(generadorToken.hash(token))
                .orElseThrow(() -> new SolicitudInvalidaException("El enlace no es valido."));

        if (registro.yaSeUso()) {
            throw new SolicitudInvalidaException("Este enlace ya fue utilizado.");
        }
        if (registro.estaVencido()) {
            throw new SolicitudInvalidaException("El enlace vencio. Solicita uno nuevo.");
        }

        registro.setUsadoEn(Instant.now());

        Usuario usuario = registro.getUsuario();
        usuario.setActivo(true);
    }

    @Transactional
    public void reenviarVerificacion(String email) {

        Usuario usuario = usuarioRepository.findByEmail(normalizar(email))
                .orElseThrow(() -> new RecursoNoEncontradoException("No encontramos esa cuenta."));

        if (Boolean.TRUE.equals(usuario.getActivo())) {
            throw new SolicitudInvalidaException("Esta cuenta ya esta confirmada.");
        }
        if (!tokenVerificacionRepository.existsByUsuarioAndUsadoEnIsNull(usuario)) {
            throw new AccesoDenegadoException("Esta cuenta esta desactivada. Contacta a la administracion.");
        }

        enviarCorreoVerificacion(usuario);
    }

    @Transactional(readOnly = true)
    public UsuarioResponse perfil(Integer id) {

        return usuarioRepository.findById(id)
                .map(usuarioMapper::toResponse)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe."));
    }


    // =========================
    // LISTAR USUARIOS
    // =========================

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listar() {

        return usuarioRepository.findAll()
                .stream()
                .map(usuarioMapper::toResponse)
                .toList();
    }


    // =========================
    // BUSCAR POR ID
    // =========================

    @Transactional(readOnly = true)
    public UsuarioResponse buscarPorId(Integer id) {

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe"));

        return usuarioMapper.toResponse(usuario);
    }


    // =========================
    // ACTUALIZAR USUARIO
    // =========================

    @Transactional
    public UsuarioResponse actualizar(
            Integer id,
            UsuarioUpdateRequest request
    ) throws JsonProcessingException {

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe"));

        Rol rol = rolRepository.findById(request.getRolId())
                .orElseThrow(() -> new RecursoNoEncontradoException("El rol no existe"));

        String email = normalizar(request.getEmail());
        Integer usuarioId = usuario.getId();
        if (usuarioRepository.findByEmail(email).filter(otro -> !otro.getId().equals(usuarioId)).isPresent()) {
            throw new ConflictoException("Ya existe una cuenta con este correo.");
        }
        request.setEmail(email);

        Rol rolAnterior = usuario.getRol();
        Sucursal sucursalAnterior = usuario.getSucursal();
        Sucursal sucursal = sucursalDelPersonal(rol, request.getSucursalId(), sucursalAnterior);

        usuarioMapper.updateEntity(usuario, request, rol, sucursal);
        if (!usuario.getActivo()) {
            tokenRefrescoRepository.revocarTodos(usuario, Instant.now());
        }

        usuario = usuarioRepository.save(usuario);

        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(), "Se actualizo un usuario",objectMapper.writeValueAsString(usuarioMapper.toResponse(usuario)));
        if (!Objects.equals(rolAnterior.getId(), rol.getId())) {
            logService.registrarCambio(TipoEvento.CAMBIO_ROL.name(), "Se cambio el rol del usuario " + usuario.getEmail(),
                    rolAnterior.getNombre(), rol.getNombre());
        }
        if (!Objects.equals(idDe(sucursalAnterior), idDe(sucursal))) {
            logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                    "Se cambio la sucursal del usuario " + usuario.getEmail(),
                    nombreDe(sucursalAnterior), nombreDe(sucursal));
        }
        return usuarioMapper.toResponse(usuario);
    }


    // =========================
    // ELIMINAR USUARIO
    // =========================

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "El usuario no existe"
                ));

        usuario.setActivo(false);
        tokenVerificacionRepository.deleteByUsuario(usuario);
        tokenRefrescoRepository.revocarTodos(usuario, Instant.now());
        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(), "Se desactivo un usuario",objectMapper.writeValueAsString(usuarioMapper.toResponse(usuario)));
    }

    /**
     * El personal (todo rol distinto de CLIENTE) debe tener una sucursal activa; los clientes no tienen.
     * Conservar la sucursal actual (aunque ya este inactiva) no se rechaza.
     */
    private Sucursal sucursalDelPersonal(Rol rol, Integer sucursalId, Sucursal actual) {

        if (Roles.CLIENTE.equals(rol.getNombre())) {
            return null;
        }
        if (sucursalId == null) {
            throw new SolicitudInvalidaException("Elige la sucursal del usuario.");
        }

        Sucursal sucursal = sucursalRepository.findById(sucursalId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La sucursal no existe."));

        boolean esLaActual = actual != null && Objects.equals(actual.getId(), sucursal.getId());
        if (!Boolean.TRUE.equals(sucursal.getActivo()) && !esLaActual) {
            throw new SolicitudInvalidaException("La sucursal " + sucursal.getNombre() + " esta desactivada.");
        }
        return sucursal;
    }

    private Integer idDe(Sucursal sucursal) {

        return sucursal == null ? null : sucursal.getId();
    }

    private String nombreDe(Sucursal sucursal) {

        return sucursal == null ? null : sucursal.getNombre();
    }

    private Rol rolPorDefecto() {

        return rolRepository.findByNombre(registroProperties.getRolPorDefecto())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe el rol '" + registroProperties.getRolPorDefecto() + "'."));
    }

    private void enviarCorreoVerificacion(Usuario usuario) {

        tokenVerificacionRepository.deleteByUsuario(usuario);

        String token = generadorToken.generar();

        tokenVerificacionRepository.save(TokenVerificacion.builder()
                .usuario(usuario)
                .tokenHash(generadorToken.hash(token))
                .expiraEn(Instant.now().plus(registroProperties.getHorasVigenciaToken(), ChronoUnit.HOURS))
                .build());

        String enlace = urlPublica + "/usuarios/verificar?token="
                + URLEncoder.encode(token, StandardCharsets.UTF_8);

        emailService.enviar(
                usuario.getEmail(),
                "Confirma tu cuenta en Panaderia SigPan",
                plantilla.verificacionCuenta(usuario.getNombre(), enlace)
        );
    }

    private String normalizar(String email) {

        return email.trim().toLowerCase();
    }
}

