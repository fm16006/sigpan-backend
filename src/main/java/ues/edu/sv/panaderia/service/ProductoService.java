package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.CanalVenta;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.config.TipoProducto;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.CanalesProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.ProductoMapper;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.repository.ProduccionRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ProductoService {

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final ProductoMapper productoMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final FormulaRepository formulaRepository;
    private final ProduccionRepository produccionRepository;
    private final MovimientoInventarioService movimientoInventarioService;
    private final InventarioSucursalService inventarioSucursalService;

    @Transactional
    public ProductoResponse crear(ProductoRequest request) throws JsonProcessingException {

        request.setCodigo(normalizarCodigo(request.getCodigo()));
        if (productoRepository.existsByCodigo(request.getCodigo())) {
            throw new ConflictoException("Ya existe un producto con el código " + request.getCodigo());
        }

        Categoria categoria = categoriaRepository.findById(request.getCategoriaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("La categoría no existe"));
        exigirCategoriaActiva(categoria, null);

        Producto producto = productoMapper.toEntity(request, categoria);

        producto = productoRepository.save(producto);
        inventarioSucursalService.abrirInventarios(producto);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(), "Se creo un nuevo producto", objectMapper.writeValueAsString(productoMapper.toResponse(producto)));
        return conCosto(producto);
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listar() {

        return listar(null);
    }

    /** Lista los productos con la existencia de la tienda en linea; si se indica el tipo, solo los de ese tipo. */
    @Transactional(readOnly = true)
    public List<ProductoResponse> listar(TipoProducto tipo) {

        return listar(tipo, sucursalEnLinea());
    }

    /**
     * Lista los productos con la existencia de una sucursal (HU-61); con {@code sucursalId} null,
     * la suma de todas las sucursales.
     */
    @Transactional(readOnly = true)
    public List<ProductoResponse> listar(TipoProducto tipo, Integer sucursalId) {

        return respuestas(productoRepository.findAll().stream()
                .filter(p -> tipo == null || p.getTipo() == tipo)
                .toList(), sucursalId);
    }

    @Transactional(readOnly = true)
    public ProductoResponse buscarPorId(Integer id) {

        return buscarPorId(id, sucursalEnLinea());
    }

    @Transactional(readOnly = true)
    public ProductoResponse buscarPorId(Integer id, Integer sucursalId) {

        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));

        return respuestas(List.of(producto), sucursalId).get(0);
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarPorCategoria(Integer categoriaId) {

        return listarPorCategoria(categoriaId, sucursalEnLinea());
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarPorCategoria(Integer categoriaId, Integer sucursalId) {

        return respuestas(productoRepository.findByCategoriaId(categoriaId), sucursalId);
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarActivos() {

        return listarActivos(null);
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarActivos(TipoProducto tipo) {

        return listarActivos(tipo, sucursalEnLinea());
    }

    /** Catalogo activo de la tienda en linea: no incluye los productos con el canal deshabilitado. */
    @Transactional(readOnly = true)
    public List<ProductoResponse> listarActivos(TipoProducto tipo, Integer sucursalId) {

        return listarActivos(tipo, sucursalId, CanalVenta.TIENDA);
    }

    /** Productos activos y habilitados en el canal indicado (null = TIENDA, el comportamiento publico). */
    @Transactional(readOnly = true)
    public List<ProductoResponse> listarActivos(TipoProducto tipo, Integer sucursalId, CanalVenta canal) {

        CanalVenta canalEfectivo = canal == null ? CanalVenta.TIENDA : canal;

        return respuestas(productoRepository.findByActivoTrue().stream()
                .filter(p -> tipo == null || p.getTipo() == tipo)
                .filter(p -> habilitadoEn(p, canalEfectivo))
                .toList(), sucursalId);
    }

    /**
     * Habilita o deshabilita manualmente un producto en el punto de venta y/o la tienda en linea.
     * Los canales omitidos no cambian. Queda en la bitacora con el valor anterior y el posterior.
     */
    @Transactional
    public ProductoResponse actualizarCanales(Integer id, CanalesProductoRequest request)
            throws JsonProcessingException {

        if (request == null || (request.getDisponiblePos() == null && request.getDisponibleTienda() == null)) {
            throw new SolicitudInvalidaException("Indica al menos un canal: disponiblePos o disponibleTienda.");
        }

        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));

        Map<String, Boolean> anterior = canales(producto);

        if (request.getDisponiblePos() != null) {
            producto.setDisponiblePos(request.getDisponiblePos());
        }
        if (request.getDisponibleTienda() != null) {
            producto.setDisponibleTienda(request.getDisponibleTienda());
        }

        producto = productoRepository.save(producto);

        Map<String, Boolean> posterior = canales(producto);
        if (!anterior.equals(posterior)) {
            logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                    "Se cambiaron los canales de venta del producto " + producto.getNombre(),
                    anterior, posterior);
        }
        return conCosto(producto);
    }

    @Transactional
    public ProductoResponse actualizar(
            Integer id,
            ProductoRequest request,
            boolean puedeCambiarPrecio
    ) throws JsonProcessingException {

        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));

        request.setCodigo(normalizarCodigo(request.getCodigo()));
        if (productoRepository.existsByCodigoAndIdNot(request.getCodigo(), id)) {
            throw new ConflictoException("Ya existe un producto con el código " + request.getCodigo());
        }

        if (!puedeCambiarPrecio && request.getPrecio() != null
                && request.getPrecio().compareTo(producto.getPrecio()) != 0) {
            throw new AccesoDenegadoException("Solo el administrador puede cambiar el precio.");
        }

        validarCambioDeTipo(producto, request.getTipo());

        Categoria categoria = categoriaRepository.findById(request.getCategoriaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("La categoría no existe"));
        exigirCategoriaActiva(categoria, producto.getCategoria());

        BigDecimal precioAnterior = producto.getPrecio();
        boolean exentoAnterior = Boolean.TRUE.equals(producto.getExentoIva());

        productoMapper.updateEntity(
                producto,
                request,
                categoria
        );

        producto = productoRepository.save(producto);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(), "Se actualizo un  producto", objectMapper.writeValueAsString(productoMapper.toResponse(producto)));
        if (precioCambio(precioAnterior, producto.getPrecio())) {
            logService.registrarCambio(TipoEvento.CAMBIO_PRECIO.name(),
                    "Se cambio el precio del producto " + producto.getNombre(),
                    precioAnterior, producto.getPrecio());
        }
        if (exentoAnterior != Boolean.TRUE.equals(producto.getExentoIva())) {
            // Solo aplica a las ventas futuras; las ya registradas conservan su desglose.
            logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                    "Se cambió la condición de exento de IVA del producto " + producto.getNombre(),
                    exentoAnterior, Boolean.TRUE.equals(producto.getExentoIva()));
        }
        return conCosto(producto);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));
        producto.setActivo(false);
        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(), "Se desactivo un producto", objectMapper.writeValueAsString(productoMapper.toResponse(producto)));
    }

    /** La categoria de un producto debe estar activa, salvo que sea la que ya tenia. */
    private static void exigirCategoriaActiva(Categoria categoria, Categoria actual) {

        boolean esLaActual = actual != null && categoria.getId() != null && categoria.getId().equals(actual.getId());
        if (Boolean.FALSE.equals(categoria.getActivo()) && !esLaActual) {
            throw new SolicitudInvalidaException("La categoría '" + categoria.getNombre() + "' está desactivada");
        }
    }

    /** Un producto con formula u ordenes de produccion no puede pasar a REVENTA. */
    private void validarCambioDeTipo(Producto producto, TipoProducto nuevo) {

        if (nuevo != TipoProducto.REVENTA || producto.getTipo() == TipoProducto.REVENTA) {
            return;
        }
        if (formulaRepository.findByProductoId(producto.getId()).isPresent()
                || produccionRepository.existsByProductoId(producto.getId())) {
            throw new ConflictoException("El producto '" + producto.getNombre()
                    + "' ya tiene fórmula u órdenes de producción: no puede pasar a reventa");
        }
    }

    /** Sucursal que atiende la tienda en linea: la del catalogo publico cuando no se pide otra. */
    private Integer sucursalEnLinea() {

        return inventarioSucursalService.sucursalEnLinea().getId();
    }

    private ProductoResponse conCosto(Producto producto) {

        return respuestas(List.of(producto), sucursalEnLinea()).get(0);
    }

    /**
     * Arma las respuestas con la existencia de la sucursal (o la suma de todas si es null) en una sola
     * consulta de existencias, y el costo promedio de los productos de reventa (HU-58).
     */
    private List<ProductoResponse> respuestas(List<Producto> productos, Integer sucursalId) {

        Map<Integer, BigDecimal> existencias = inventarioSucursalService.existenciasProductos(sucursalId);

        return productos.stream()
                .map(producto -> {
                    ProductoResponse respuesta = productoMapper.toResponse(
                            producto, existencias.getOrDefault(producto.getId(), BigDecimal.ZERO), sucursalId);
                    respuesta.setCostoPromedio(producto.esReventa()
                            ? movimientoInventarioService.costoVigenteProductoEn(producto.getId(), sucursalId)
                            : null);
                    return respuesta;
                })
                .toList();
    }

    private static boolean habilitadoEn(Producto producto, CanalVenta canal) {

        return canal == CanalVenta.POS
                ? !Boolean.FALSE.equals(producto.getDisponiblePos())
                : !Boolean.FALSE.equals(producto.getDisponibleTienda());
    }

    private static Map<String, Boolean> canales(Producto producto) {

        Map<String, Boolean> canales = new LinkedHashMap<>();
        canales.put("disponiblePos", !Boolean.FALSE.equals(producto.getDisponiblePos()));
        canales.put("disponibleTienda", !Boolean.FALSE.equals(producto.getDisponibleTienda()));
        return canales;
    }

    private static boolean precioCambio(BigDecimal anterior, BigDecimal nuevo) {

        if (anterior == null || nuevo == null) {
            return anterior != nuevo;
        }
        return anterior.compareTo(nuevo) != 0;
    }

    private static String normalizarCodigo(String codigo) {
        return codigo == null ? null : codigo.trim().toUpperCase(Locale.ROOT);
    }
}
