package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.config.TipoMoviento;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.CompraLineaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.CompraRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CompraItemResponse;
import ues.edu.sv.panaderia.modelo.dto.response.CompraResponse;
import ues.edu.sv.panaderia.modelo.entity.Compra;
import ues.edu.sv.panaderia.modelo.entity.CompraDetalle;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Proveedor;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.mapper.CompraMapper;
import ues.edu.sv.panaderia.repository.CompraDetalleRepository;
import ues.edu.sv.panaderia.repository.CompraRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.ProveedorRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * HU-57: compras a proveedores. Cada línea genera una ENTRADA de inventario reutilizando
 * {@link MovimientoInventarioService}, de modo que el costo promedio ponderado se actualiza
 * y el documento queda en el movimiento. Todo ocurre en una sola transacción.
 */
@Service
@RequiredArgsConstructor
public class CompraService {

    private static final int LIMITE_MAXIMO_ULTIMAS = 50;

    private final CompraRepository compraRepository;
    private final CompraDetalleRepository compraDetalleRepository;
    private final ProveedorRepository proveedorRepository;
    private final MateriaPrimaRepository materiaPrimaRepository;
    private final ProductoRepository productoRepository;
    private final InventarioSucursalService inventarioSucursalService;
    private final MovimientoInventarioService movimientoInventarioService;
    private final CompraMapper mapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final Clock reloj;

    @Transactional
    public CompraResponse registrar(CompraRequest request) throws JsonProcessingException {

        return registrar(request, null);
    }

    /**
     * Registra la compra y entra la mercaderia a una sucursal (HU-61): la indicada en la solicitud;
     * si no, la del usuario que registra; si tampoco, la principal.
     */
    @Transactional
    public CompraResponse registrar(CompraRequest request, Integer usuarioId) throws JsonProcessingException {

        Sucursal sucursal = inventarioSucursalService.sucursalDe(request.getSucursalId(), usuarioId);
        if (!Boolean.TRUE.equals(sucursal.getActivo())) {
            throw new SolicitudInvalidaException("La sucursal " + sucursal.getNombre() + " está desactivada");
        }

        Proveedor proveedor = proveedorRepository.findById(request.getProveedorId())
                .orElseThrow(() -> new RecursoNoEncontradoException("El proveedor no existe"));
        if (!Boolean.TRUE.equals(proveedor.getActivo())) {
            throw new SolicitudInvalidaException("El proveedor '" + proveedor.getNombre()
                    + "' está inactivo: reactive el proveedor para registrarle compras");
        }
        if (request.getFecha().isAfter(LocalDate.now(reloj))) {
            throw new SolicitudInvalidaException("La fecha de la compra no puede ser futura");
        }

        String numero = request.getNumeroDocumento().trim();
        if (compraRepository.existsByProveedorIdAndNumeroDocumento(proveedor.getId(), numero)) {
            throw new ConflictoException("El proveedor '" + proveedor.getNombre()
                    + "' ya tiene registrada una compra con el documento " + numero);
        }

        Compra compra = Compra.builder()
                .proveedor(proveedor)
                .sucursal(sucursal)
                .tipoDocumento(request.getTipoDocumento())
                .numeroDocumento(numero)
                .fecha(request.getFecha())
                .total(BigDecimal.ZERO)
                .build();

        List<CompraLineaRequest> lineas = request.getLineas();
        if (lineas == null || lineas.isEmpty()) {
            throw new SolicitudInvalidaException("La compra debe tener al menos una línea");
        }

        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < lineas.size(); i++) {
            CompraDetalle detalle = armarLinea(lineas.get(i), i + 1, compra);
            compra.getLineas().add(detalle);
            total = total.add(detalle.subtotal());
        }
        compra.setTotal(total.setScale(2, RoundingMode.HALF_UP));

        compra = compraRepository.saveAndFlush(compra);

        String documento = request.getTipoDocumento().name() + " " + numero;
        String motivo = "Compra #" + compra.getId() + " a " + proveedor.getNombre()
                + " (" + sucursal.getNombre() + ")";
        for (CompraDetalle detalle : compra.getLineas()) {
            registrarEntrada(detalle, sucursal, documento, motivo);
        }

        CompraResponse respuesta = mapper.toResponse(compra, true);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(),
                "Se registró la compra " + documento + " a " + proveedor.getNombre(),
                objectMapper.writeValueAsString(respuesta));
        return respuesta;
    }

    /** Lista las compras filtradas por proveedor, rango de fechas (inclusive) y texto libre. */
    @Transactional(readOnly = true)
    public List<CompraResponse> listar(Integer proveedorId, LocalDate desde, LocalDate hasta, String texto) {

        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new SolicitudInvalidaException("La fecha inicial no puede ser posterior a la final");
        }

        String busqueda = texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT);

        Specification<Compra> filtro = (raiz, consulta, cb) -> {
            var proveedor = raiz.join("proveedor", JoinType.INNER);
            List<Predicate> condiciones = new ArrayList<>();
            if (proveedorId != null) {
                condiciones.add(cb.equal(proveedor.get("id"), proveedorId));
            }
            if (desde != null) {
                condiciones.add(cb.greaterThanOrEqualTo(raiz.get("fecha"), desde));
            }
            if (hasta != null) {
                condiciones.add(cb.lessThanOrEqualTo(raiz.get("fecha"), hasta));
            }
            if (!busqueda.isEmpty()) {
                String patron = "%" + busqueda + "%";
                condiciones.add(cb.or(
                        cb.like(cb.lower(raiz.get("numeroDocumento")), patron),
                        cb.like(cb.lower(proveedor.get("nombre")), patron)));
            }
            return cb.and(condiciones.toArray(new Predicate[0]));
        };

        return compraRepository.findAll(filtro,
                        Sort.by(Sort.Order.desc("fecha"), Sort.Order.desc("id")))
                .stream()
                .map(c -> mapper.toResponse(c, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public CompraResponse buscarPorId(Integer id) {

        Compra compra = compraRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La compra no existe"));
        return mapper.toResponse(compra, true);
    }

    /** Últimas compras de una materia prima o de un producto de reventa, con su proveedor. */
    @Transactional(readOnly = true)
    public List<CompraItemResponse> ultimas(Integer materiaPrimaId, Integer productoId, Integer limite) {

        if ((materiaPrimaId == null) == (productoId == null)) {
            throw new SolicitudInvalidaException("Debe indicar la materia prima o el producto, pero no ambos");
        }
        int tope = limite == null || limite < 1 ? 5 : Math.min(limite, LIMITE_MAXIMO_ULTIMAS);
        PageRequest pagina = PageRequest.of(0, tope);

        List<CompraDetalle> detalles = materiaPrimaId != null
                ? compraDetalleRepository.ultimasDeMateriaPrima(materiaPrimaId, pagina)
                : compraDetalleRepository.ultimasDeProducto(productoId, pagina);

        return detalles.stream().map(mapper::toItem).toList();
    }

    private CompraDetalle armarLinea(CompraLineaRequest linea, int numero, Compra compra) {

        if ((linea.getMateriaPrimaId() == null) == (linea.getProductoId() == null)) {
            throw new SolicitudInvalidaException("La línea " + numero
                    + " debe indicar una materia prima o un producto de reventa, pero no ambos");
        }
        if (linea.getCantidad() == null || linea.getCantidad().signum() <= 0) {
            throw new SolicitudInvalidaException("La cantidad de la línea " + numero + " debe ser mayor que cero");
        }
        if (linea.getCostoUnitario() == null || linea.getCostoUnitario().signum() < 0) {
            throw new SolicitudInvalidaException("El costo unitario de la línea " + numero + " no puede ser negativo");
        }

        CompraDetalle.CompraDetalleBuilder detalle = CompraDetalle.builder()
                .compra(compra)
                .cantidad(linea.getCantidad())
                .costoUnitario(linea.getCostoUnitario());

        if (linea.getMateriaPrimaId() != null) {
            MateriaPrima materia = materiaPrimaRepository.findById(linea.getMateriaPrimaId())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "La materia prima de la línea " + numero + " no existe"));
            if (!Boolean.TRUE.equals(materia.getActivo())) {
                throw new SolicitudInvalidaException("La materia prima '" + materia.getNombre() + "' está inactiva");
            }
            detalle.materiaPrima(materia);
        } else {
            Producto producto = productoRepository.findById(linea.getProductoId())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "El producto de la línea " + numero + " no existe"));
            if (!producto.esReventa()) {
                throw new SolicitudInvalidaException("El producto '" + producto.getNombre()
                        + "' es elaborado: solo se compran productos de reventa");
            }
            if (!Boolean.TRUE.equals(producto.getActivo())) {
                throw new SolicitudInvalidaException("El producto '" + producto.getNombre() + "' está inactivo");
            }
            detalle.producto(producto);
        }
        return detalle.build();
    }

    private void registrarEntrada(CompraDetalle detalle, Sucursal sucursal, String documento, String motivo)
            throws JsonProcessingException {

        if (detalle.getMateriaPrima() != null) {
            InventarioMateriaPrima inventario =
                    inventarioSucursalService.materiaEn(detalle.getMateriaPrima(), sucursal);

            MovimientoInventarioRequest entrada = new MovimientoInventarioRequest();
            entrada.setInventarioId(inventario.getId());
            entrada.setTipo(TipoMoviento.ENTRADA.name());
            entrada.setCantidad(detalle.getCantidad());
            entrada.setCostoInicial(detalle.getCostoUnitario());
            entrada.setDocumento(documento);
            entrada.setMotivo(motivo);
            movimientoInventarioService.crear(entrada);
            return;
        }

        InventarioProducto inventario = inventarioSucursalService.productoEn(detalle.getProducto(), sucursal);

        MovimientoProductoRequest entrada = new MovimientoProductoRequest();
        entrada.setInventarioId(inventario.getId());
        entrada.setTipo(TipoMoviento.ENTRADA.name());
        entrada.setCantidad(detalle.getCantidad());
        entrada.setCostoInicial(detalle.getCostoUnitario());
        entrada.setDocumento(documento);
        entrada.setMotivo(motivo);
        movimientoInventarioService.crear(entrada);
    }
}
