package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.ConflictoException;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.dto.request.PromocionProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.PromocionProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Promocion;
import ues.edu.sv.panaderia.modelo.entity.PromocionProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.PromocionProductoMapper;
import ues.edu.sv.panaderia.repository.PromocionProductoRepository;
import ues.edu.sv.panaderia.repository.PromocionRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PromocionProductoService {

    private final PromocionProductoRepository repository;
    private final PromocionRepository promocionRepository;
    private final ProductoRepository productoRepository;
    private final PromocionProductoMapper mapper;
    private final LogService logService;
    private final ObjectMapper  objectMapper;

    @Transactional
    public PromocionProductoResponse crear(
            PromocionProductoRequest request
    ) throws JsonProcessingException {

        Promocion promocion = promocionRepository.findById(
                request.getPromocionId()
        ).orElseThrow(() -> new RecursoNoEncontradoException("La promoción no existe"));

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));

        validarDuplicado(promocion, producto, 0);

        PromocionProducto promocionProducto =
                mapper.toEntity(
                        request,
                        promocion,
                        producto
                );

        promocionProducto = repository.save(
                promocionProducto
        );

        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name()
                , "Se ha agregado la promocion "+promocionProducto.getPromocion().getNombre() +" ha el producto "+promocionProducto.getProducto().getNombre()
                ,objectMapper.writeValueAsString(mapper.toResponse(promocionProducto)));
        return mapper.toResponse(promocionProducto);
    }

    @Transactional(readOnly = true)
    public List<PromocionProductoResponse> listar() {

        return repository.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PromocionProductoResponse buscarPorId(
            Integer id
    ) {

        PromocionProducto promocionProducto =
                repository.findById(id)
                        .orElseThrow(() -> new RecursoNoEncontradoException("La relación promoción-producto no existe"));

        return mapper.toResponse(promocionProducto);
    }

    @Transactional(readOnly = true)
    public List<PromocionProductoResponse> listarPorPromocion(
            Integer promocionId
    ) {

        return repository.findByPromocionId(promocionId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PromocionProductoResponse> listarPorProducto(
            Integer productoId
    ) {

        return repository.findByProductoId(productoId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional
    public PromocionProductoResponse actualizar(
            Integer id,
            PromocionProductoRequest request
    ) throws JsonProcessingException {

        PromocionProducto promocionProducto =
                repository.findById(id)
                        .orElseThrow(() -> new RecursoNoEncontradoException("La relación promoción-producto no existe"));

        Promocion promocion = promocionRepository.findById(
                request.getPromocionId()
        ).orElseThrow(() -> new RecursoNoEncontradoException("La promoción no existe"));

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));

        validarDuplicado(promocion, producto, promocionProducto.getId());

        mapper.updateEntity(
                promocionProducto,
                request,
                promocion,
                producto
        );

        promocionProducto = repository.save(
                promocionProducto
        );

        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name()
                , "Se ha actualizado la promocion "+promocionProducto.getPromocion().getNombre() +" ha el producto "+promocionProducto.getProducto().getNombre()
                ,objectMapper.writeValueAsString(mapper.toResponse(promocionProducto)));
        return mapper.toResponse(promocionProducto);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        PromocionProducto promocionProducto =
                repository.findById(id)
                        .orElseThrow(() -> new RecursoNoEncontradoException("La relación promoción-producto no existe"));
        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name()
                , "Se ha actualizado la promocion "+promocionProducto.getPromocion().getNombre() +" ha el producto "+promocionProducto.getProducto().getNombre()
                ,objectMapper.writeValueAsString(mapper.toResponse(promocionProducto)));
        repository.delete(promocionProducto);
    }

    private void validarDuplicado(Promocion promocion, Producto producto, Integer id) {

        if (repository.existsByPromocionIdAndProductoIdAndIdNot(promocion.getId(), producto.getId(), id)) {
            throw new ConflictoException("El producto '" + producto.getNombre() + "' ya esta en la promocion");
        }
    }
}
