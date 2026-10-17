package ues.edu.sv.panaderia.service;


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

@Service
@RequiredArgsConstructor
public class LogService {

    private final LogRepository logRepository;
    private final EventoRepository eventoRepository;
    private final UsuarioRepository usuarioRepository;
    private final LogMapper logMapper;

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

    @Transactional(readOnly = true)
    public List<LogResponse> obtenerTodos(int init, int page, LocalDate desde, LocalDate hasta) {
        Pageable pageable = PageRequest.of(init, page);

        return logRepository.buscarPorFecha(desde.atStartOfDay(), hasta.plusDays(1).atStartOfDay(), pageable)
                .stream()
                .map(logMapper::toResponse)
                .sorted(Comparator.comparing(
                        LogResponse::getFecha,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ))
                .toList();
    }

}
