
package ues.edu.sv.panaderia.service;

import java.util.Arrays;

import ues.edu.sv.panaderia.excepcion.ConflictoException;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.mapper.EventoMapper;
import ues.edu.sv.panaderia.modelo.dto.request.EventoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.EventoRequestUpdate;
import ues.edu.sv.panaderia.modelo.dto.response.EventoResponse;
import ues.edu.sv.panaderia.modelo.entity.Evento;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.EventoRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class EventoService {

    private final EventoRepository eventoRepository;
    private final UsuarioRepository usuarioRepository;
    private final EventoMapper eventoMapper;
    private  final LogService logService;

    public EventoResponse crear(EventoRequest request) {


        Evento evento = eventoMapper.toEntity(request);
//        evento.setUsuario(usuario);

        Evento eventoGuardado = eventoRepository.save(evento);

        logService.guardar(TipoEvento.ENVIO_CORREO.name(),"TEST",null);
        return eventoMapper.toResponse(eventoGuardado);
    }

    @Transactional(readOnly = true)
    public List<EventoResponse> listarTodos() {
        return eventoRepository.findAll()
                .stream()
                .map(eventoMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public EventoResponse obtenerPorId(Integer id) {

        Evento evento = eventoRepository.findById(id)
                .orElseThrow(() ->
                        new RecursoNoEncontradoException("Evento no encontrado"));

        return eventoMapper.toResponse(evento);
    }

//    @Transactional(readOnly = true)
//    public List<EventoResponse> listarPorUsuario(Integer usuarioId) {
//
//        if (!usuarioRepository.existsById(usuarioId)) {
//            throw new RuntimeException("Usuario no encontrado");
//        }
//
//        return eventoRepository.findByUsuarioId(usuarioId)
//                .stream()
//                .map(eventoMapper::toResponse)
//                .toList();
//    }

    public EventoResponse actualizar(
            Integer id,
            EventoRequestUpdate request
    ) {

        Evento evento = eventoRepository.findById(id)
                .orElseThrow(() ->
                        new RecursoNoEncontradoException("Evento no encontrado"));
        validarNoEsDelSistema(evento);

//        Usuario usuario = usuarioRepository.findById(request.getUsuarioId())
//                .orElseThrow(() ->
//                        new RuntimeException("Usuario no encontrado"));

        eventoMapper.updateEntity(request, evento);
//        evento.setUsuario(usuario);

        Evento eventoActualizado = eventoRepository.save(evento);

        return eventoMapper.toResponse(eventoActualizado);
    }

    public void eliminar(Integer id) {

        Evento evento = eventoRepository.findById(id)
                .orElseThrow(() ->
                        new RecursoNoEncontradoException("Evento no encontrado"));
        validarNoEsDelSistema(evento);

        eventoRepository.delete(evento);
    }

    private void validarNoEsDelSistema(Evento evento) {

        if (Arrays.stream(TipoEvento.values()).anyMatch(tipo -> tipo.name().equals(evento.getTitulo()))) {
            throw new ConflictoException("El evento " + evento.getTitulo() + " es del sistema y no se puede modificar ni eliminar");
        }
    }
}
