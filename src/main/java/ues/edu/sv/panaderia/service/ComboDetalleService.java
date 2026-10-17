package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.ConflictoException;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.dto.request.ComboDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ComboDetalleResponse;
import ues.edu.sv.panaderia.modelo.entity.Combo;
import ues.edu.sv.panaderia.modelo.entity.ComboDetalle;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.ComboDetalleMapper;
import ues.edu.sv.panaderia.repository.ComboDetalleRepository;
import ues.edu.sv.panaderia.repository.ComboRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ComboDetalleService {

    private final ComboDetalleRepository repository;
    private final ComboRepository comboRepository;
    private final ProductoRepository productoRepository;
    private final ComboDetalleMapper mapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final ComboService comboService;

    @Transactional
    public ComboDetalleResponse crear(
            ComboDetalleRequest request
    ) throws JsonProcessingException {

        Combo combo = comboRepository.findById(
                request.getComboId()
        ).orElseThrow(() -> new RecursoNoEncontradoException("El combo no existe"));

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));

        validarDuplicado(combo, producto, 0);

        ComboDetalle detalle = mapper.toEntity(
                request,
                combo,
                producto
        );

        detalle = repository.save(detalle);
        comboService.validarPrecio(combo);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(),
                "se ha agrego un detalle al combo "+detalle.getCombo().getNombre(),
                objectMapper.writeValueAsString(mapper.toResponse(detalle)));
        return mapper.toResponse(detalle);
    }

    @Transactional(readOnly = true)
    public List<ComboDetalleResponse> listar() {

        return repository.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ComboDetalleResponse buscarPorId(
            Integer id
    ) {

        ComboDetalle detalle = repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El detalle del combo no existe"));

        return mapper.toResponse(detalle);
    }

    @Transactional(readOnly = true)
    public List<ComboDetalleResponse> listarPorCombo(
            Integer comboId
    ) {

        return repository.findByComboId(comboId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ComboDetalleResponse> listarPorProducto(
            Integer productoId
    ) {

        return repository.findByProductoId(productoId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional
    public ComboDetalleResponse actualizar(
            Integer id,
            ComboDetalleRequest request
    ) throws JsonProcessingException {

        ComboDetalle detalle = repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El detalle del combo no existe"));

        Combo combo = comboRepository.findById(
                request.getComboId()
        ).orElseThrow(() -> new RecursoNoEncontradoException("El combo no existe"));

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));

        validarDuplicado(combo, producto, detalle.getId());

        mapper.updateEntity(
                detalle,
                request,
                combo,
                producto
        );

        detalle = repository.save(detalle);
        comboService.validarPrecio(combo);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se ha actualizo un detalle al combo "+detalle.getCombo().getNombre(),
                objectMapper.writeValueAsString(mapper.toResponse(detalle)));
        return mapper.toResponse(detalle);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        ComboDetalle detalle = repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El detalle del combo no existe"));
        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(),
                "se ha elimino un detalle al combo "+detalle.getCombo().getNombre(),
                objectMapper.writeValueAsString(mapper.toResponse(detalle)));
        repository.delete(detalle);
    }

    private void validarDuplicado(Combo combo, Producto producto, Integer id) {

        if (repository.existsByComboIdAndProductoIdAndIdNot(combo.getId(), producto.getId(), id)) {
            throw new ConflictoException("El producto '" + producto.getNombre() + "' ya esta en el combo");
        }
    }
}
