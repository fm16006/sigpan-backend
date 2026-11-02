package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.config.TipoMoviento;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.CuentaBloqueadaException;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.AnulacionVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;
import ues.edu.sv.panaderia.modelo.mapper.VentaDetalleMapper;
import ues.edu.sv.panaderia.modelo.mapper.VentaMapper;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.repository.VentaDetalleRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * HU-37: anular una venta de mostrador. El administrador anula directamente; el cajero anula sus ventas del dia
 * con la autorizacion (correo y contrasena) de un administrador. Devuelve el inventario y queda en bitacora.
 */
@Service
@RequiredArgsConstructor
public class AnulacionVentaService {

    private final VentaRepository ventaRepository;
    private final VentaDetalleRepository ventaDetalleRepository;
    private final UsuarioRepository usuarioRepository;
    private final SesionService sesionService;
    private final MovimientoInventarioService movimientoInventarioService;
    private final InventarioSucursalService inventarioSucursalService;
    private final VentaMapper ventaMapper;
    private final VentaDetalleMapper ventaDetalleMapper;
    private final LogService logService;
    private final Clock reloj;

    @Transactional(noRollbackFor = {AccesoDenegadoException.class, CuentaBloqueadaException.class})
    public VentaResponse anular(Integer ventaId, AnulacionVentaRequest request, Integer usuarioId, boolean esAdmin)
            throws JsonProcessingException {

        // Con bloqueo: dos anulaciones simultaneas no pueden devolver el inventario dos veces.
        Venta venta = ventaRepository.buscarParaActualizar(ventaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La venta no existe."));
        if (!VentaService.TIPO_MOSTRADOR.equals(venta.getTipo())) {
            throw new ConflictoException("Los pedidos en línea se cancelan desde el panel de pedidos.");
        }
        if (VentaService.ANULADA.equals(venta.getEstado())) {
            throw new ConflictoException("La venta #" + ventaId + " ya está anulada.");
        }
        if (!VentaService.COMPLETADA.equals(venta.getEstado())) {
            throw new ConflictoException("Solo se anulan ventas completadas.");
        }

        Integer autorizador = esAdmin ? usuarioId : autorizar(venta, request, usuarioId);

        for (VentaDetalle detalle : VentaService.enOrdenDeBloqueo(ventaDetalleRepository.findByVentaId(venta.getId()))) {
            devolver(detalle, venta);
        }

        venta.setEstado(VentaService.ANULADA);
        venta.setMotivoAnulacion(request.motivo().trim());
        venta.setFechaAnulacion(LocalDateTime.now(reloj));
        venta.setAnuladaPor(usuarioId);
        venta.setAutorizadaPor(autorizador);

        Map<String, Object> despues = new LinkedHashMap<>();
        despues.put("estado", VentaService.ANULADA);
        despues.put("motivo", venta.getMotivoAnulacion());
        despues.put("anuladaPor", usuarioId);
        despues.put("autorizadaPor", autorizador);
        logService.registrarCambio(TipoEvento.ANULACION_VENTA.name(),
                "se anulo la venta " + venta.getId() + ": " + venta.getMotivoAnulacion(),
                Map.of("estado", VentaService.COMPLETADA, "total", venta.getTotal()), despues);

        List<VentaDetalle> detalles = ventaDetalleRepository.findByVentaId(venta.getId());
        return ventaMapper.toResponse(venta, detalles.stream().map(ventaDetalleMapper::toResponse).toList());
    }

    private Integer autorizar(Venta venta, AnulacionVentaRequest request, Integer usuarioId) {

        if (venta.getUsuario() == null || !venta.getUsuario().getId().equals(usuarioId)) {
            throw new AccesoDenegadoException("Solo podés anular tus propias ventas.");
        }
        if (!venta.getFecha().toLocalDate().equals(LocalDate.now(reloj))) {
            throw new AccesoDenegadoException("Solo se anulan ventas del día; las anteriores las anula un administrador.");
        }
        if (request.autorizadorEmail() == null || request.autorizadorEmail().isBlank()
                || request.autorizadorPassword() == null || request.autorizadorPassword().isEmpty()) {
            throw new SolicitudInvalidaException("La anulación necesita la autorización de un administrador.");
        }
        Usuario admin = usuarioRepository.findByEmail(request.autorizadorEmail().trim().toLowerCase())
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .filter(u -> u.getRol() != null && Roles.ADMINISTRADOR.equals(u.getRol().getNombre()))
                .filter(u -> u.getPassword() != null && sesionService.claveCorrecta(u, request.autorizadorPassword()))
                .orElseThrow(() -> new AccesoDenegadoException("La autorización no es válida."));
        return admin.getId();
    }

    private void devolver(VentaDetalle detalle, Venta venta) throws JsonProcessingException {

        if (Boolean.TRUE.equals(venta.getEncargo()) && detalle.getCostoUnitario() == null) {
            return;
        }
        InventarioProducto inventario = inventarioSucursalService.productoEn(detalle.getProducto());
        MovimientoProductoRequest entrada = new MovimientoProductoRequest();
        entrada.setInventarioId(inventario.getId());
        entrada.setTipo(TipoMoviento.ENTRADA.name());
        entrada.setCantidad(BigDecimal.valueOf(detalle.getCantidad()));
        entrada.setMotivo("Anulación de la venta #" + venta.getId());
        entrada.setCostoInicial(detalle.getCostoUnitario() != null ? detalle.getCostoUnitario()
                : movimientoInventarioService.costoVigenteProducto(inventario.getId()));
        movimientoInventarioService.crear(entrada);
    }
}
