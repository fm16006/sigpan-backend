package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.DireccionClienteRequest;
import ues.edu.sv.panaderia.modelo.dto.request.PerfilRequest;
import ues.edu.sv.panaderia.modelo.dto.response.DireccionClienteResponse;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.modelo.entity.DireccionCliente;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.mapper.UsuarioMapper;
import ues.edu.sv.panaderia.repository.DireccionClienteRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.util.List;
import java.util.Map;

/** HU-15: perfil y direcciones de entrega del cliente. */
@Service
@RequiredArgsConstructor
public class CuentaClienteService {

    static final int MAXIMO_DIRECCIONES = 10;

    private final UsuarioRepository usuarioRepository;
    private final DireccionClienteRepository direccionRepository;
    private final UsuarioMapper usuarioMapper;
    private final LogService logService;

    @Transactional
    public UsuarioResponse actualizarPerfil(Integer usuarioId, PerfilRequest request) throws JsonProcessingException {

        Usuario usuario = usuario(usuarioId);
        Map<String, String> antes = Map.of("nombre", usuario.getNombre(),
                "telefono", usuario.getTelefono() == null ? "" : usuario.getTelefono());
        usuario.setNombre(request.nombre().trim());
        usuario.setTelefono(limpio(request.telefono()));
        logService.registrarCambio(TipoEvento.ACTUALIZAR_DATOS_CUENTA.name(), "el cliente actualizo su perfil",
                antes, Map.of("nombre", usuario.getNombre(),
                        "telefono", usuario.getTelefono() == null ? "" : usuario.getTelefono()));
        return usuarioMapper.toResponse(usuario);
    }

    @Transactional(readOnly = true)
    public List<DireccionClienteResponse> direcciones(Integer usuarioId) {
        return direccionRepository.findByUsuarioIdOrderByPredeterminadaDescAliasAsc(usuarioId).stream()
                .map(CuentaClienteService::respuesta).toList();
    }

    @Transactional
    public DireccionClienteResponse agregar(Integer usuarioId, DireccionClienteRequest request) {

        Usuario usuario = usuario(usuarioId);
        long actuales = direccionRepository.countByUsuarioId(usuarioId);
        if (actuales >= MAXIMO_DIRECCIONES) {
            throw new SolicitudInvalidaException("Podés guardar hasta " + MAXIMO_DIRECCIONES + " direcciones.");
        }
        boolean predeterminada = actuales == 0 || Boolean.TRUE.equals(request.predeterminada());
        if (predeterminada) {
            quitarPredeterminada(usuarioId, null);
        }
        DireccionCliente direccion = direccionRepository.save(DireccionCliente.builder()
                .usuario(usuario)
                .alias(request.alias().trim())
                .direccion(request.direccion().trim())
                .referencia(limpio(request.referencia()))
                .telefono(limpio(request.telefono()))
                .predeterminada(predeterminada)
                .build());
        return respuesta(direccion);
    }

    @Transactional
    public DireccionClienteResponse actualizar(Integer usuarioId, Integer id, DireccionClienteRequest request) {

        DireccionCliente direccion = propia(usuarioId, id);
        if (Boolean.TRUE.equals(request.predeterminada()) && !direccion.getPredeterminada()) {
            quitarPredeterminada(usuarioId, id);
            direccion.setPredeterminada(true);
        }
        direccion.setAlias(request.alias().trim());
        direccion.setDireccion(request.direccion().trim());
        direccion.setReferencia(limpio(request.referencia()));
        direccion.setTelefono(limpio(request.telefono()));
        return respuesta(direccion);
    }

    @Transactional
    public void eliminar(Integer usuarioId, Integer id) {

        DireccionCliente direccion = propia(usuarioId, id);
        boolean eraPredeterminada = direccion.getPredeterminada();
        direccionRepository.delete(direccion);
        direccionRepository.flush();
        if (eraPredeterminada) {
            direccionRepository.findByUsuarioIdOrderByPredeterminadaDescAliasAsc(usuarioId).stream().findFirst()
                    .ifPresent(otra -> otra.setPredeterminada(true));
        }
    }

    private void quitarPredeterminada(Integer usuarioId, Integer excepto) {
        direccionRepository.findByUsuarioIdOrderByPredeterminadaDescAliasAsc(usuarioId).stream()
                .filter(d -> d.getPredeterminada() && !d.getId().equals(excepto))
                .forEach(d -> d.setPredeterminada(false));
        direccionRepository.flush();
    }

    private DireccionCliente propia(Integer usuarioId, Integer id) {
        return direccionRepository.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La dirección no existe"));
    }

    private Usuario usuario(Integer id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe"));
    }

    private static DireccionClienteResponse respuesta(DireccionCliente d) {
        return new DireccionClienteResponse(d.getId(), d.getAlias(), d.getDireccion(), d.getReferencia(),
                d.getTelefono(), Boolean.TRUE.equals(d.getPredeterminada()));
    }

    private static String limpio(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
