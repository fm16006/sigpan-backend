package ues.edu.sv.panaderia.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;

import ues.edu.sv.panaderia.modelo.dto.response.ComboPosLineaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ComboPosResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.repository.CategoriaRepository;

import ues.edu.sv.panaderia.repository.ComboDetalleRepository;

import ues.edu.sv.panaderia.modelo.entity.ComboDetalle;

import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.dto.request.ComboRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ComboResponse;
import ues.edu.sv.panaderia.modelo.entity.Combo;
import ues.edu.sv.panaderia.modelo.mapper.ComboMapper;
import ues.edu.sv.panaderia.repository.ComboRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ComboService {

    private final ComboRepository comboRepository;
    private final ComboMapper comboMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final ComboDetalleRepository comboDetalleRepository;
    private final CategoriaRepository categoriaRepository;
    private final InventarioSucursalService inventarioSucursalService;

    @Transactional
    public ComboResponse crear(ComboRequest request) throws JsonProcessingException {

        Combo combo = comboMapper.toEntity(request, categoriaDe(request.getCategoriaId(), null));

        combo = comboRepository.save(combo);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(),
                "se ha creado un nuevo compo",
                objectMapper.writeValueAsString(comboMapper.toResponse(combo)));
        return comboMapper.toResponse(combo);
    }

    @Transactional(readOnly = true)
    public List<ComboResponse> listar() {

        return comboRepository.findAll()
                .stream()
                .map(comboMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ComboResponse> listarActivos() {

        return comboRepository.findByActivoTrue()
                .stream()
                .map(comboMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ComboResponse buscarPorId(Integer id) {

        Combo combo = comboRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El combo no existe"));

        return comboMapper.toResponse(combo);
    }

    @Transactional
    public ComboResponse actualizar(
            Integer id,
            ComboRequest request
    ) throws JsonProcessingException {

        Combo combo = comboRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El combo no existe"));

        comboMapper.updateEntity(combo, request, categoriaDe(request.getCategoriaId(), combo.getCategoria()));
        validarPrecio(combo);

        combo = comboRepository.save(combo);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se ha actualizado un  compo",
                objectMapper.writeValueAsString(comboMapper.toResponse(combo)));
        return comboMapper.toResponse(combo);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        Combo combo = comboRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El combo no existe"));

        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(),
                "se ha eliminado un compo",
                objectMapper.writeValueAsString(comboMapper.toResponse(combo)));
        comboRepository.delete(combo);
    }

    /**
     * Combos activos que se pueden vender en el punto de venta de una sucursal: todos sus productos
     * estan activos y habilitados en el POS, y se indica cuantos combos completos alcanzan con la
     * existencia de la sucursal (el minimo, entre sus lineas, de existencia / cantidad).
     * Sin {@code sucursalId} se usa la del usuario y, si no tiene, la principal.
     */
    @Transactional(readOnly = true)
    public List<ComboPosResponse> listarParaPos(Integer sucursalId, Integer usuarioId) {

        Integer sucursal = inventarioSucursalService.sucursalDe(sucursalId, usuarioId).getId();
        Map<Integer, BigDecimal> existencias = inventarioSucursalService.existenciasProductos(sucursal);

        Map<Integer, List<ComboDetalle>> lineasPorCombo = new LinkedHashMap<>();
        for (ComboDetalle detalle : comboDetalleRepository.findByComboActivoTrue()) {
            lineasPorCombo.computeIfAbsent(detalle.getCombo().getId(), k -> new ArrayList<>()).add(detalle);
        }

        List<ComboPosResponse> respuesta = new ArrayList<>();
        for (Combo combo : comboRepository.findByActivoTrue()) {
            List<ComboDetalle> lineas = lineasPorCombo.getOrDefault(combo.getId(), List.of());
            if (lineas.isEmpty() || !lineas.stream().allMatch(ComboService::vendibleEnPos)) {
                continue;
            }

            int alcanza = lineas.stream()
                    .mapToInt(l -> alcanzan(existencias.get(l.getProducto().getId()), l.getCantidad()))
                    .min()
                    .orElse(0);

            respuesta.add(ComboPosResponse.builder()
                    .id(combo.getId())
                    .nombre(combo.getNombre())
                    .descripcion(combo.getDescripcion())
                    .precio(combo.getPrecio())
                    .categoriaId(combo.getCategoria() == null ? null : combo.getCategoria().getId())
                    .categoria(combo.getCategoria() == null ? null : combo.getCategoria().getNombre())
                    .sucursalId(sucursal)
                    .disponible(alcanza)
                    .lineas(lineas.stream()
                            .map(l -> ComboPosLineaResponse.builder()
                                    .productoId(l.getProducto().getId())
                                    .producto(l.getProducto().getNombre())
                                    .cantidad(l.getCantidad())
                                    .precio(l.getProducto().getPrecio())
                                    .build())
                            .toList())
                    .build());
        }
        respuesta.sort(Comparator.comparing(ComboPosResponse::getNombre, String.CASE_INSENSITIVE_ORDER));
        return respuesta;
    }

    private static boolean vendibleEnPos(ComboDetalle detalle) {

        Producto producto = detalle.getProducto();
        return producto != null
                && !Boolean.FALSE.equals(producto.getActivo())
                && !Boolean.FALSE.equals(producto.getDisponiblePos())
                && detalle.getCantidad() != null && detalle.getCantidad() > 0;
    }

    /** Cuantas veces cabe la cantidad en la existencia (parte entera; nunca negativo). */
    static int alcanzan(BigDecimal existencia, int cantidad) {

        if (existencia == null || existencia.signum() <= 0) {
            return 0;
        }
        return existencia.divideToIntegralValue(BigDecimal.valueOf(cantidad)).intValue();
    }

    /**
     * Categoria del combo: opcional; si se indica debe existir y estar activa (salvo que sea la que
     * el combo ya tenia, para poder editarlo aunque su categoria se haya desactivado).
     */
    private Categoria categoriaDe(Integer categoriaId, Categoria actual) {

        if (categoriaId == null) {
            return null;
        }
        Categoria categoria = categoriaRepository.findById(categoriaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La categoría no existe"));
        boolean esLaActual = actual != null && categoriaId.equals(actual.getId());
        if (!Boolean.TRUE.equals(categoria.getActivo()) && !esLaActual) {
            throw new SolicitudInvalidaException("La categoría '" + categoria.getNombre() + "' está desactivada");
        }
        return categoria;
    }

    void validarPrecio(Combo combo) {

        List<ComboDetalle> detalles = comboDetalleRepository.findByComboId(combo.getId());
        if (detalles.isEmpty()) {
            return;
        }

        BigDecimal suma = detalles.stream()
                .map(d -> d.getProducto().getPrecio().multiply(BigDecimal.valueOf(d.getCantidad())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (combo.getPrecio().compareTo(suma) >= 0) {
            throw new SolicitudInvalidaException("El precio del combo ($" + combo.getPrecio()
                    + ") debe ser menor que la suma de sus productos ($" + suma + ")");
        }
    }
}
