package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.dto.request.ProveedorRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProveedorResponse;
import ues.edu.sv.panaderia.modelo.entity.Proveedor;
import ues.edu.sv.panaderia.modelo.mapper.CompraMapper;
import ues.edu.sv.panaderia.repository.CompraRepository;
import ues.edu.sv.panaderia.repository.ProveedorRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** HU-57: catálogo de proveedores. */
@Service
@RequiredArgsConstructor
public class ProveedorService {

    private final ProveedorRepository proveedorRepository;
    private final CompraRepository compraRepository;
    private final CompraMapper mapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;

    @Transactional
    public ProveedorResponse crear(ProveedorRequest request) throws JsonProcessingException {

        limpiar(request);
        if (proveedorRepository.existsByNombreIgnoreCase(request.getNombre())) {
            throw new ConflictoException("Ya existe un proveedor con el nombre " + request.getNombre());
        }
        if (request.getNit() != null && proveedorRepository.existsByNit(request.getNit())) {
            throw new ConflictoException("Ya existe un proveedor con el NIT " + request.getNit());
        }

        Proveedor proveedor = proveedorRepository.save(Proveedor.builder()
                .nombre(request.getNombre())
                .contacto(request.getContacto())
                .telefono(request.getTelefono())
                .email(request.getEmail())
                .nit(request.getNit())
                .activo(request.getActivo() == null || request.getActivo())
                .build());

        ProveedorResponse respuesta = mapper.toResponse(proveedor, 0L, null);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(),
                "Se registró el proveedor " + proveedor.getNombre(),
                objectMapper.writeValueAsString(respuesta));
        return respuesta;
    }

    /** Lista los proveedores; filtra por estado y por texto (nombre, contacto o NIT). */
    @Transactional(readOnly = true)
    public List<ProveedorResponse> listar(Boolean activo, String texto) {

        String busqueda = texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT);
        Map<Integer, ProveedorRepository.ResumenCompras> resumenes = resumenes();

        return proveedorRepository.findAll().stream()
                .filter(p -> activo == null || p.getActivo().equals(activo))
                .filter(p -> busqueda.isEmpty() || contiene(p, busqueda))
                .sorted((a, b) -> a.getNombre().compareToIgnoreCase(b.getNombre()))
                .map(p -> conResumen(p, resumenes.get(p.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public ProveedorResponse buscarPorId(Integer id) {

        Proveedor proveedor = buscar(id);
        return conResumen(proveedor, resumenes().get(id));
    }

    @Transactional
    public ProveedorResponse actualizar(Integer id, ProveedorRequest request) throws JsonProcessingException {

        Proveedor proveedor = buscar(id);
        ProveedorResponse anterior = conResumen(proveedor, resumenes().get(id));

        limpiar(request);
        if (proveedorRepository.existsByNombreIgnoreCaseAndIdNot(request.getNombre(), id)) {
            throw new ConflictoException("Ya existe un proveedor con el nombre " + request.getNombre());
        }
        if (request.getNit() != null && proveedorRepository.existsByNitAndIdNot(request.getNit(), id)) {
            throw new ConflictoException("Ya existe un proveedor con el NIT " + request.getNit());
        }

        proveedor.setNombre(request.getNombre());
        proveedor.setContacto(request.getContacto());
        proveedor.setTelefono(request.getTelefono());
        proveedor.setEmail(request.getEmail());
        proveedor.setNit(request.getNit());
        if (request.getActivo() != null) {
            proveedor.setActivo(request.getActivo());
        }
        proveedorRepository.save(proveedor);

        ProveedorResponse respuesta = conResumen(proveedor, resumenes().get(id));
        logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "Se actualizó el proveedor " + proveedor.getNombre(), anterior, respuesta);
        return respuesta;
    }

    @Transactional
    public ProveedorResponse cambiarEstado(Integer id, boolean activo) throws JsonProcessingException {

        Proveedor proveedor = buscar(id);
        ProveedorResponse anterior = conResumen(proveedor, resumenes().get(id));

        proveedor.setActivo(activo);
        proveedorRepository.save(proveedor);

        ProveedorResponse respuesta = conResumen(proveedor, resumenes().get(id));
        logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                (activo ? "Se reactivó" : "Se desactivó") + " el proveedor " + proveedor.getNombre(),
                anterior, respuesta);
        return respuesta;
    }

    /**
     * Elimina el proveedor; si ya tiene compras se desactiva en lugar de borrarse,
     * para conservar el historial.
     */
    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        Proveedor proveedor = buscar(id);

        if (compraRepository.existsByProveedorId(id)) {
            cambiarEstado(id, false);
            return;
        }
        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(),
                "Se eliminó el proveedor " + proveedor.getNombre(),
                objectMapper.writeValueAsString(mapper.toResponse(proveedor, 0L, null)));
        proveedorRepository.delete(proveedor);
    }

    private Proveedor buscar(Integer id) {
        return proveedorRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El proveedor no existe"));
    }

    private Map<Integer, ProveedorRepository.ResumenCompras> resumenes() {
        Map<Integer, ProveedorRepository.ResumenCompras> mapa = new HashMap<>();
        proveedorRepository.resumenDeCompras().forEach(r -> mapa.put(r.getProveedorId(), r));
        return mapa;
    }

    private ProveedorResponse conResumen(Proveedor proveedor, ProveedorRepository.ResumenCompras resumen) {
        return mapper.toResponse(proveedor,
                resumen == null ? 0L : resumen.getCompras(),
                resumen == null ? null : resumen.getUltimaCompra());
    }

    private static boolean contiene(Proveedor p, String busqueda) {
        return p.getNombre().toLowerCase(Locale.ROOT).contains(busqueda)
                || p.getContacto().toLowerCase(Locale.ROOT).contains(busqueda)
                || (p.getNit() != null && p.getNit().toLowerCase(Locale.ROOT).contains(busqueda));
    }

    private static void limpiar(ProveedorRequest request) {
        request.setNombre(request.getNombre().trim());
        request.setContacto(request.getContacto().trim());
        request.setTelefono(request.getTelefono().trim());
        request.setEmail(request.getEmail().trim());
        request.setNit(request.getNit() == null || request.getNit().isBlank() ? null : request.getNit().trim());
    }
}
