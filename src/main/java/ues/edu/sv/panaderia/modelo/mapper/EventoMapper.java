
package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.EventoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.EventoRequestUpdate;
import ues.edu.sv.panaderia.modelo.dto.response.EventoResponse;
import ues.edu.sv.panaderia.modelo.entity.Evento;

@Component
public class EventoMapper {

    public Evento toEntity(EventoRequest request) {
        Evento evento = new Evento();
        evento.setTitulo(request.getTitulo());
        evento.setDescripcion(request.getDescripcion());
        evento.setEstado(request.isEstado());
        return evento;
    }

    public void updateEntity(
            EventoRequestUpdate request,
            Evento evento
    ) {
        evento.setTitulo(request.getTitulo());
        evento.setDescripcion(request.getDescripcion());
        evento.setEstado(request.isEstado());
    }

    public EventoResponse toResponse(Evento evento) {
        EventoResponse response = new EventoResponse();

        response.setId(evento.getId());
        response.setTitulo(evento.getTitulo());
        response.setDescripcion(evento.getDescripcion());
        response.setEstado(evento.isEstado());

        return response;
    }
}
