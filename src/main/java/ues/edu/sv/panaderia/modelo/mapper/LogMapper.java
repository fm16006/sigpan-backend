
package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.LogRequest;
import ues.edu.sv.panaderia.modelo.dto.response.LogResponse;
import ues.edu.sv.panaderia.modelo.entity.Evento;
import ues.edu.sv.panaderia.modelo.entity.Log;
import ues.edu.sv.panaderia.modelo.entity.Usuario;

@Component
public class LogMapper {

    public Log toEntity(
            LogRequest request,
            Evento evento,
            Usuario usuario) {

        return Log.builder()
                .evento(evento)
                .usuario(usuario)
                .mensaje(request.getMensaje())
                .valor(request.getValor())
                .build();
    }

    public LogResponse toResponse(Log log) {
        return LogResponse.builder()
                .id(log.getId())
                .eventoId(log.getEvento().getId())
                .eventoTitulo(log.getEvento().getTitulo())
                .usuarioId(log.getUsuario().getId())
                .mensaje(log.getMensaje())
                .valorAnterior(log.getValorAnterior())
                .valorPosterior(log.getValor())
                .fecha(log.getFecha())
                .build();
    }
}
