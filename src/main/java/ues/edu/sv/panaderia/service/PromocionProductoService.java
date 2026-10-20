package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.config.AlcancePromocion;
import ues.edu.sv.panaderia.repository.PromocionCategoriaRepository;
import ues.edu.sv.panaderia.modelo.entity.PromocionCategoria;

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
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PromocionProductoService {

    private final PromocionProductoRepository repository;
    private final PromocionRepository promocionRepository;
    private final PromocionCategoriaRepository promocionCategoriaRepository;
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

        if (promocion.getAlcance() != null && promocion.getAlcance() != AlcancePromocion.PRODUCTOS) {
            throw new ConflictoException(promocion.getAlcance() == AlcancePromocion.TODOS
                    ? "La promoción aplica a todos los productos; cambiá su alcance para elegir productos uno a uno."
                    : "La promoción aplica por categoría; cambiá su alcance para elegir productos uno a uno.");
        }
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

        List<PromocionProductoResponse> respuesta = repository.findByPromocionId(promocionId)
                .stream()
                .map(mapper::toResponse)
                .collect(Collectors.toCollection(java.util.ArrayList::new));

        // HU-64: con alcance TODOS o CATEGORIAS no hay vinculos guardados; se muestran los productos activos
        // alcanzados hoy (sin id de vinculo, porque no se pueden quitar uno a uno).
        Promocion promocion = promocionRepository.findById(promocionId).orElse(null);
        if (promocion != null && promocion.getAlcance() == AlcancePromocion.TODOS) {
            productoRepository.findByActivoTrue().forEach(p -> respuesta.add(alcanzado(promocion, p)));
        } else if (promocion != null && promocion.getAlcance() == AlcancePromocion.CATEGORIAS) {
            Set<Integer> categorias = promocionCategoriaRepository.findByIdPromocionId(promocionId).stream()
                    .map(PromocionCategoria::categoriaId)
                    .collect(Collectors.toSet());
            productoRepository.findByActivoTrue().stream()
                    .filter(p -> categorias.contains(p.getCategoria().getId()))
                    .forEach(p -> respuesta.add(alcanzado(promocion, p)));
        }
        return respuesta;
    }

    @Transactional(readOnly = true)
    public List<PromocionProductoResponse> listarPorProducto(
            Integer productoId
    ) {

        List<PromocionProductoResponse> respuesta = repository.findByProductoId(productoId)
                .stream()
                .map(mapper::toResponse)
                .collect(Collectors.toCollection(java.util.ArrayList::new));

        // HU-64: tambien las promociones que alcanzan al producto por TODOS o por su categoria.
        productoRepository.findById(productoId).ifPresent(producto -> {
            Integer categoriaId = producto.getCategoria().getId();
            Set<Integer> porCategoria = promocionCategoriaRepository.findAll().stream()
                    .filter(c -> c.categoriaId().equals(categoriaId))
                    .map(PromocionCategoria::promocionId)
                    .collect(Collectors.toSet());
            promocionRepository.findAll().stream()
                    .filter(p -> p.getAlcance() == AlcancePromocion.TODOS
                            || (p.getAlcance() == AlcancePromocion.CATEGORIAS && porCategoria.contains(p.getId())))
                    .forEach(p -> respuesta.add(alcanzado(p, producto)));
        });
        return respuesta;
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

    private PromocionProductoResponse alcanzado(Promocion promocion, Producto producto) {

        return PromocionProductoResponse.builder()
                .promocionId(promocion.getId())
                .promocion(promocion.getNombre())
                .productoId(producto.getId())
                .producto(producto.getNombre())
                .build();
    }

    private void validarDuplicado(Promocion promocion, Producto producto, Integer id) {

        if (repository.existsByPromocionIdAndProductoIdAndIdNot(promocion.getId(), producto.getId(), id)) {
            throw new ConflictoException("El producto '" + producto.getNombre() + "' ya esta en la promocion");
        }
    }
}
