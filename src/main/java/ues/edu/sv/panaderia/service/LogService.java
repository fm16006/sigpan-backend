package ues.edu.sv.panaderia.service;


import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.request.LogRequest;
import ues.edu.sv.panaderia.modelo.dto.response.LogResponse;
import ues.edu.sv.panaderia.modelo.entity.Evento;
import ues.edu.sv.panaderia.modelo.entity.Log;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.mapper.LogMapper;
import ues.edu.sv.panaderia.repository.EventoRepository;
import ues.edu.sv.panaderia.repository.LogRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Bitacora de operaciones sensibles.
 *
 * <p>Cambios de precio, ajustes de inventario, anulaciones y cambios de rol/permisos
 * se registran con {@link #registrarCambio}, que guarda el valor anterior y el posterior.
 *
 * <p>Descuentos manuales: el sistema todavia no maneja descuentos manuales (las ventas
 * registran descuento cero). Cuando exista esa funcionalidad se agregara su evento
 * (por ejemplo DESCUENTO_MANUAL) en TipoEvento y se registrara con {@link #registrarCambio}.
 */
@Service
@RequiredArgsConstructor
public class LogService {

    private final LogRepository logRepository;
    private final EventoRepository eventoRepository;
    private final UsuarioRepository usuarioRepository;
    private final LogMapper logMapper;
    private final ObjectMapper objectMapper;

    @Transactional
    public LogResponse guardar(LogRequest request) {

        Evento evento = eventoRepository.findById(request.getEventoId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Evento no encontrado"));

        Usuario usuario = usuarioRepository.findById(request.getUsuarioId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Usuario no encontrado"));

        Log log = logMapper.toEntity(request, evento, usuario);

        Log logGuardado = logRepository.save(log);

        return logMapper.toResponse(logGuardado);
    }


    @Transactional
    public Log guardar(Usuario usuario, Evento evento, String mensaje) {

        Log log = Log.builder()
                .usuario(usuario)
                .evento(evento)
                .mensaje(mensaje)
                .build();

        return logRepository.save(log);
    }

    @Transactional
    public Log guardar(String titulo, String mensaje, String valor) {

        return guardarComo(usuarioAutenticado(), titulo, mensaje, valor);
    }

    @Transactional
    public Log guardarComo(Usuario usuario, String titulo, String mensaje, String valor) {

        Log log = Log.builder()
                .usuario(usuario)
                .evento(evento(titulo))
                .mensaje(mensaje)
                .valor(valor)
                .build();

        return logRepository.save(log);
    }

    /**
     * Registra una operacion sensible guardando el estado anterior y el posterior del dato.
     * Ambos valores se serializan como JSON; un valor nulo se guarda como null.
     */
    @Transactional
    public Log registrarCambio(String titulo, String mensaje, Object valorAnterior, Object valorPosterior)
            throws JsonProcessingException {

        Log log = Log.builder()
                .usuario(usuarioAutenticado())
                .evento(evento(titulo))
                .mensaje(mensaje)
                .valorAnterior(serializar(valorAnterior))
                .valor(serializar(valorPosterior))
                .build();

        return logRepository.save(log);
    }

    private String serializar(Object valor) throws JsonProcessingException {

        return valor == null ? null : objectMapper.writeValueAsString(valor);
    }

    private Evento evento(String titulo) {

        return eventoRepository.findFirstByTituloOrderByIdAsc(titulo)
                .orElseGet(() -> eventoRepository.save(Evento.builder()
                        .titulo(titulo)
                        .descripcion(titulo)
                        .estado(true)
                        .build()));
    }

    private Usuario usuarioAutenticado() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new IllegalStateException(
                    "No hay un usuario autenticado mediante JWT");
        }

        Integer usuarioId = Math.toIntExact(Long.parseLong(jwt.getSubject()));

        return usuarioRepository.findById(usuarioId)
                .orElseThrow(() ->
                        new IllegalStateException("No se encontró el usuario autenticado"));
    }

    /**
     * Rango de la consulta [desde, hasta): desde el inicio del dia "desde" hasta el
     * final del dia "hasta", ambos inclusive.
     */
    static Rango rangoDeFechas(LocalDate desde, LocalDate hasta) {

        return new Rango(desde.atStartOfDay(), hasta.plusDays(1).atStartOfDay());
    }

    record Rango(LocalDateTime desde, LocalDateTime hasta) {
    }

    @Transactional(readOnly = true)
    public List<LogResponse> obtenerTodos(int init, int page, LocalDate desde, LocalDate hasta) {
        Pageable pageable = PageRequest.of(init, page);
        Rango rango = rangoDeFechas(desde, hasta);

        return logRepository.buscarPorFecha(rango.desde(), rango.hasta(), pageable)
                .stream()
                .map(logMapper::toResponse)
                .sorted(Comparator.comparing(
                        LogResponse::getFecha,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ))
                .toList();
    }

}
