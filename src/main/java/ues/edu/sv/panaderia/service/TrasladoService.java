package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.config.TipoMoviento;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.TrasladoLineaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.TrasladoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoInventarioResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoProductoResponse;
import ues.edu.sv.panaderia.modelo.dto.response.TrasladoResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Traslado;
import ues.edu.sv.panaderia.modelo.entity.TrasladoDetalle;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.mapper.TrasladoMapper;
import ues.edu.sv.panaderia.repository.InventarioMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.TrasladoRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * HU-61: traslados de materia prima y producto entre sucursales.
 *
 * <p>Cada linea genera una SALIDA en la sucursal de origen y una ENTRADA en la de destino, con el mismo
 * documento (TRA-000123) y el costo promedio que tenia el articulo en el origen, reutilizando
 * {@link MovimientoInventarioService}. Todo ocurre en una sola transaccion: si algo falla no se mueve nada.
 * El origen nunca queda en negativo: las filas de inventario del origen se bloquean (escritura pesimista),
 * se verifica la existencia de todas las lineas y, si falta algo, se rechaza con la lista de faltantes.
 */
@Service
@RequiredArgsConstructor
public class TrasladoService {

    private static final String PREFIJO_DOCUMENTO = "TRA-";

    private final TrasladoRepository trasladoRepository;
    private final InventarioSucursalService inventarioSucursalService;
    private final InventarioMateriaPrimaRepository inventarioMateriaPrimaRepository;
    private final InventarioProductoRepository inventarioProductoRepository;
    private final MateriaPrimaRepository materiaPrimaRepository;
    private final ProductoRepository productoRepository;
    private final UsuarioRepository usuarioRepository;
    private final MovimientoInventarioService movimientoInventarioService;
    private final TrasladoMapper mapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final Clock reloj;

    /** Documento de un traslado a partir de su id: TRA-000123. */
    public static String documentoDe(Integer id) {
        return PREFIJO_DOCUMENTO + String.format("%06d", id);
    }

    @Transactional(rollbackFor = Exception.class)
    public TrasladoResponse registrar(TrasladoRequest request, Integer usuarioId) throws JsonProcessingException {

        if (request.getSucursalOrigenId() == null || request.getSucursalDestinoId() == null) {
            throw new SolicitudInvalidaException("Debe indicar la sucursal de origen y la de destino");
        }
        if (request.getSucursalOrigenId().equals(request.getSucursalDestinoId())) {
            throw new SolicitudInvalidaException("La sucursal de origen y la de destino deben ser distintas");
        }

        Sucursal origen = sucursalActiva(request.getSucursalOrigenId(), "de origen");
        Sucursal destino = sucursalActiva(request.getSucursalDestinoId(), "de destino");

        LocalDate hoy = LocalDate.now(reloj);
        LocalDate fecha = request.getFecha() == null ? hoy : request.getFecha();
        if (fecha.isAfter(hoy)) {
            throw new SolicitudInvalidaException("La fecha del traslado no puede ser futura");
        }

        List<Linea> lineas = armarLineas(request.getLineas());
        validarExistencias(lineas, origen);

        Usuario usuario = usuarioId == null ? null : usuarioRepository.findById(usuarioId).orElse(null);
        String nota = request.getNota() == null || request.getNota().isBlank() ? null : request.getNota().trim();

        Traslado traslado = trasladoRepository.saveAndFlush(Traslado.builder()
                .sucursalOrigen(origen)
                .sucursalDestino(destino)
                .fecha(fecha)
                .nota(nota)
                .usuario(usuario)
                .build());
        traslado.setDocumento(documentoDe(traslado.getId()));

        String motivoSalida = "Traslado " + traslado.getDocumento() + " hacia " + destino.getNombre();
        String motivoEntrada = "Traslado " + traslado.getDocumento() + " desde " + origen.getNombre();

        for (Linea linea : lineas) {
            BigDecimal costo = linea.materia != null
                    ? trasladarMateria(linea, origen, destino, traslado.getDocumento(), motivoSalida, motivoEntrada)
                    : trasladarProducto(linea, origen, destino, traslado.getDocumento(), motivoSalida, motivoEntrada);

            traslado.getLineas().add(TrasladoDetalle.builder()
                    .traslado(traslado)
                    .materiaPrima(linea.materia)
                    .producto(linea.producto)
                    .cantidad(linea.cantidad)
                    .costoUnitario(costo)
                    .build());
        }

        traslado = trasladoRepository.saveAndFlush(traslado);

        TrasladoResponse respuesta = mapper.toResponse(traslado, true);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(),
                "Se registró el traslado " + traslado.getDocumento() + " de " + origen.getNombre()
                        + " a " + destino.getNombre(),
                objectMapper.writeValueAsString(respuesta));
        return respuesta;
    }

    /** Traslados, el mas reciente primero; con {@code sucursalId}, los que salieron de ella o llegaron a ella. */
    @Transactional(readOnly = true)
    public List<TrasladoResponse> listar(Integer sucursalId) {

        List<Traslado> traslados = sucursalId == null
                ? trasladoRepository.findAllByOrderByFechaDescIdDesc()
                : trasladoRepository.findDeSucursal(inventarioSucursalService.validarSucursal(sucursalId));

        return traslados.stream().map(t -> mapper.toResponse(t, false)).toList();
    }

    @Transactional(readOnly = true)
    public TrasladoResponse buscarPorId(Integer id) {

        return mapper.toResponse(trasladoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El traslado no existe")), true);
    }

    // =========================
    // PASOS DEL TRASLADO
    // =========================

    private Sucursal sucursalActiva(Integer id, String rol) {

        Sucursal sucursal = inventarioSucursalService.sucursal(id);
        if (!Boolean.TRUE.equals(sucursal.getActivo())) {
            throw new SolicitudInvalidaException(
                    "La sucursal " + rol + " (" + sucursal.getNombre() + ") está desactivada");
        }
        return sucursal;
    }

    /** Valida cada linea, resuelve su articulo y suma las repetidas. Queda ordenada para bloquear siempre igual. */
    private List<Linea> armarLineas(List<TrasladoLineaRequest> pedidas) {

        if (pedidas == null || pedidas.isEmpty()) {
            throw new SolicitudInvalidaException("El traslado debe tener al menos una línea");
        }

        Map<String, Linea> unicas = new LinkedHashMap<>();

        for (int i = 0; i < pedidas.size(); i++) {
            TrasladoLineaRequest pedida = pedidas.get(i);
            int numero = i + 1;

            if ((pedida.getMateriaPrimaId() == null) == (pedida.getProductoId() == null)) {
                throw new SolicitudInvalidaException("La línea " + numero
                        + " debe indicar una materia prima o un producto, pero no ambos");
            }
            if (pedida.getCantidad() == null || pedida.getCantidad().signum() <= 0) {
                throw new SolicitudInvalidaException("La cantidad de la línea " + numero + " debe ser mayor que cero");
            }

            if (pedida.getMateriaPrimaId() != null) {
                MateriaPrima materia = materiaPrimaRepository.findById(pedida.getMateriaPrimaId())
                        .orElseThrow(() -> new RecursoNoEncontradoException(
                                "La materia prima de la línea " + numero + " no existe"));
                if (!Boolean.TRUE.equals(materia.getActivo())) {
                    throw new SolicitudInvalidaException("La materia prima '" + materia.getNombre() + "' está inactiva");
                }
                unicas.merge("M" + materia.getId(), new Linea(materia, null, pedida.getCantidad()), Linea::sumar);
            } else {
                Producto producto = productoRepository.findById(pedida.getProductoId())
                        .orElseThrow(() -> new RecursoNoEncontradoException(
                                "El producto de la línea " + numero + " no existe"));
                if (!Boolean.TRUE.equals(producto.getActivo())) {
                    throw new SolicitudInvalidaException("El producto '" + producto.getNombre() + "' está inactivo");
                }
                unicas.merge("P" + producto.getId(), new Linea(null, producto, pedida.getCantidad()), Linea::sumar);
            }
        }

        // Materias primas primero y por id: el orden de bloqueo es siempre el mismo (evita interbloqueos).
        List<Linea> ordenadas = new ArrayList<>(unicas.values());
        ordenadas.sort((a, b) -> {
            if ((a.materia != null) != (b.materia != null)) {
                return a.materia != null ? -1 : 1;
            }
            return Integer.compare(a.articuloId(), b.articuloId());
        });
        return ordenadas;
    }

    /**
     * Bloquea las filas de inventario del origen y comprueba que alcancen. Si falta algo se rechaza todo el
     * traslado listando cada articulo faltante.
     */
    private void validarExistencias(List<Linea> lineas, Sucursal origen) {

        List<String> faltantes = new ArrayList<>();

        for (Linea linea : lineas) {
            BigDecimal disponible;
            String nombre;
            String unidad;

            if (linea.materia != null) {
                disponible = inventarioMateriaPrimaRepository
                        .bloquearPorMateriaPrimaYSucursal(linea.materia.getId(), origen.getId())
                        .map(InventarioMateriaPrima::getCantidad)
                        .orElse(BigDecimal.ZERO);
                nombre = linea.materia.getNombre();
                unidad = " " + linea.materia.getUnidadMedida();
            } else {
                disponible = inventarioProductoRepository
                        .bloquearPorProductoYSucursal(linea.producto.getId(), origen.getId())
                        .map(InventarioProducto::getCantidad)
                        .orElse(BigDecimal.ZERO);
                nombre = linea.producto.getNombre();
                unidad = "";
            }

            if (disponible.compareTo(linea.cantidad) < 0) {
                faltantes.add(nombre + " (disponible " + texto(disponible) + unidad
                        + ", requerido " + texto(linea.cantidad) + unidad + ")");
            }
        }

        if (!faltantes.isEmpty()) {
            throw new SolicitudInvalidaException("No hay existencia suficiente en " + origen.getNombre()
                    + ": " + String.join(", ", faltantes) + ".");
        }
    }

    private BigDecimal trasladarMateria(
            Linea linea, Sucursal origen, Sucursal destino,
            String documento, String motivoSalida, String motivoEntrada
    ) throws JsonProcessingException {

        InventarioMateriaPrima inventarioOrigen = inventarioSucursalService.materiaEn(linea.materia, origen);

        MovimientoInventarioRequest salida = new MovimientoInventarioRequest();
        salida.setInventarioId(inventarioOrigen.getId());
        salida.setTipo(TipoMoviento.SALIDA.name());
        salida.setCantidad(linea.cantidad);
        salida.setMotivo(motivoSalida);
        salida.setDocumento(documento);
        MovimientoInventarioResponse salio = movimientoInventarioService.crear(salida);
        BigDecimal costo = salio.getCostoFinal();

        MovimientoInventarioRequest entrada = new MovimientoInventarioRequest();
        entrada.setInventarioId(inventarioSucursalService.materiaEn(linea.materia, destino).getId());
        entrada.setTipo(TipoMoviento.ENTRADA.name());
        entrada.setCantidad(linea.cantidad);
        entrada.setCostoInicial(costo);
        entrada.setMotivo(motivoEntrada);
        entrada.setDocumento(documento);
        movimientoInventarioService.crear(entrada);

        return costo;
    }

    private BigDecimal trasladarProducto(
            Linea linea, Sucursal origen, Sucursal destino,
            String documento, String motivoSalida, String motivoEntrada
    ) throws JsonProcessingException {

        InventarioProducto inventarioOrigen = inventarioSucursalService.productoEn(linea.producto, origen);

        MovimientoProductoRequest salida = new MovimientoProductoRequest();
        salida.setInventarioId(inventarioOrigen.getId());
        salida.setTipo(TipoMoviento.SALIDA.name());
        salida.setCantidad(linea.cantidad);
        salida.setMotivo(motivoSalida);
        salida.setDocumento(documento);
        MovimientoProductoResponse salio = movimientoInventarioService.crear(salida);
        BigDecimal costo = salio.getCostoFinal();

        MovimientoProductoRequest entrada = new MovimientoProductoRequest();
        entrada.setInventarioId(inventarioSucursalService.productoEn(linea.producto, destino).getId());
        entrada.setTipo(TipoMoviento.ENTRADA.name());
        entrada.setCantidad(linea.cantidad);
        entrada.setCostoInicial(costo);
        entrada.setMotivo(motivoEntrada);
        entrada.setDocumento(documento);
        movimientoInventarioService.crear(entrada);

        return costo;
    }

    private static String texto(BigDecimal valor) {
        return valor.stripTrailingZeros().toPlainString();
    }

    /** Linea ya resuelta: el articulo (una materia prima o un producto) y la cantidad total pedida. */
    private static final class Linea {

        private final MateriaPrima materia;
        private final Producto producto;
        private BigDecimal cantidad;

        private Linea(MateriaPrima materia, Producto producto, BigDecimal cantidad) {
            this.materia = materia;
            this.producto = producto;
            this.cantidad = cantidad;
        }

        private static Linea sumar(Linea existente, Linea otra) {
            existente.cantidad = existente.cantidad.add(otra.cantidad);
            return existente;
        }

        private int articuloId() {
            return materia != null ? materia.getId() : producto.getId();
        }
    }
}
