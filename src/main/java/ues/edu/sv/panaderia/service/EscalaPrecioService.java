package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.EscalaPrecioRequest;
import ues.edu.sv.panaderia.modelo.dto.response.EscalaPrecioResponse;
import ues.edu.sv.panaderia.modelo.entity.EscalaPrecio;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.EscalaPrecioMapper;
import ues.edu.sv.panaderia.repository.EscalaPrecioRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.util.List;

/** Tramos de precio por cantidad (HU-26). */
@Service
@RequiredArgsConstructor
public class EscalaPrecioService {

    private final EscalaPrecioRepository repository;
    private final ProductoRepository productoRepository;
    private final EscalaPrecioMapper mapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;

    @Transactional
    public EscalaPrecioResponse crear(EscalaPrecioRequest request) throws JsonProcessingException {

        Producto producto = buscarProducto(request.getProductoId());
        EscalaPrecio escala = mapper.toEntity(request, producto);
        validarTramo(escala, null);

        escala = repository.save(escala);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(),
                "se ha creado un tramo de precio por cantidad para " + producto.getNombre(),
                objectMapper.writeValueAsString(mapper.toResponse(escala)));
        return mapper.toResponse(escala);
    }

    @Transactional(readOnly = true)
    public List<EscalaPrecioResponse> listar() {

        return repository.findAll().stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<EscalaPrecioResponse> listarPorProducto(Integer productoId) {

        return repository.findByProductoIdOrderByCantidadMinimaAsc(productoId).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public EscalaPrecioResponse buscarPorId(Integer id) {

        return mapper.toResponse(buscar(id));
    }

    @Transactional
    public EscalaPrecioResponse actualizar(Integer id, EscalaPrecioRequest request)
            throws JsonProcessingException {

        EscalaPrecio escala = buscar(id);
        Producto producto = buscarProducto(request.getProductoId());
        mapper.updateEntity(escala, request, producto);
        validarTramo(escala, id);

        escala = repository.save(escala);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se ha actualizado un tramo de precio por cantidad de " + producto.getNombre(),
                objectMapper.writeValueAsString(mapper.toResponse(escala)));
        return mapper.toResponse(escala);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        EscalaPrecio escala = buscar(id);
        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(),
                "se ha eliminado un tramo de precio por cantidad",
                objectMapper.writeValueAsString(mapper.toResponse(escala)));
        repository.delete(escala);
    }

    /**
     * Valida que los tramos activos de un producto no se traslapen: no puede haber dos con la misma
     * cantidad minima y el precio unitario debe bajar al subir la cantidad.
     */
    void validarTramo(EscalaPrecio escala, Integer idExcluido) {

        if (!Boolean.TRUE.equals(escala.getActivo())) {
            return;
        }

        Integer cantidad = escala.getCantidadMinima();
        BigDecimal precio = escala.getPrecioUnitario();
        Integer productoId = escala.getProducto().getId();

        List<EscalaPrecio> otros = repository.findByProductoIdOrderByCantidadMinimaAsc(productoId).stream()
                .filter(EscalaPrecio::getActivo)
                .filter(e -> idExcluido == null || !idExcluido.equals(e.getId()))
                .toList();

        for (EscalaPrecio otro : otros) {
            if (otro.getCantidadMinima().equals(cantidad)) {
                throw new SolicitudInvalidaException("Ya existe un tramo activo desde " + cantidad
                        + " unidades para este producto. Los tramos no pueden traslaparse.");
            }
        }

        EscalaPrecio anterior = null;
        EscalaPrecio siguiente = null;
        for (EscalaPrecio otro : otros) {
            if (otro.getCantidadMinima() < cantidad) {
                anterior = otro;
            } else if (siguiente == null) {
                siguiente = otro;
            }
        }

        if (anterior != null && anterior.getPrecioUnitario().compareTo(precio) <= 0) {
            throw new SolicitudInvalidaException("El precio unitario debe bajar al subir la cantidad: desde "
                    + anterior.getCantidadMinima() + " unidades cuesta " + anterior.getPrecioUnitario()
                    + " y desde " + cantidad + " debe costar menos.");
        }
        if (siguiente != null && siguiente.getPrecioUnitario().compareTo(precio) >= 0) {
            throw new SolicitudInvalidaException("El precio unitario debe bajar al subir la cantidad: desde "
                    + cantidad + " unidades cuesta " + precio + " y desde " + siguiente.getCantidadMinima()
                    + " debe costar menos.");
        }
    }

    private EscalaPrecio buscar(Integer id) {

        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El tramo de precio no existe"));
    }

    private Producto buscarProducto(Integer productoId) {

        return productoRepository.findById(productoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));
    }
}
