package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.EstadosPedido;
import ues.edu.sv.panaderia.modelo.dto.response.VentaDetalleResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.Venta;

import java.util.List;

@Component
public class VentaMapper {

    public VentaResponse toResponse(Venta venta) {

        return VentaResponse.builder()
                .id(venta.getId())
                .usuarioId(
                        venta.getUsuario() != null
                                ? venta.getUsuario().getId()
                                : null
                )
                .usuario(
                        venta.getUsuario() != null
                                ? venta.getUsuario().getNombre()
                                : null
                )
                .cajaId(venta.getCaja() != null ? venta.getCaja().getId() : null)
                .caja(venta.getCaja() != null ? venta.getCaja().getNombre() : null)
                .tipo(venta.getTipo())
                .estado(venta.getEstado())
                .fecha(venta.getFecha())
                .subtotal(venta.getSubtotal())
                .descuento(venta.getDescuento())
                .total(venta.getTotal())
                .aplicaIva(venta.getAplicaIva())
                .ivaIncluido(venta.getIvaIncluido())
                .tasaIvaAplicada(venta.getTasaIvaAplicada())
                .ventasGravadas(venta.getVentasGravadas())
                .ventasExentas(venta.getVentasExentas())
                .iva(venta.getIva())
                .metodoPago(venta.getMetodoPago())
                .efectivoRecibido(venta.getEfectivoRecibido())
                .montoTarjeta(venta.getMontoTarjeta())
                .cambio(venta.getCambio())
                .modalidad(venta.getModalidad())
                .fechaProgramada(venta.getFechaProgramada())
                .direccionEntrega(venta.getDireccionEntrega())
                .telefonoContacto(venta.getTelefonoContacto())
                .encargo(Boolean.TRUE.equals(venta.getEncargo()))
                .motivoAnulacion(venta.getMotivoAnulacion())
                .fechaAnulacion(venta.getFechaAnulacion())
                .turnoId(venta.getTurno() != null ? venta.getTurno().getId() : null)
                .siguienteEstado(EstadosPedido.siguiente(venta))
                .tipoDte(venta.getTipoDte())
                .numeroControl(venta.getNumeroControl())
                .codigoGeneracion(venta.getCodigoGeneracion())
                .condicionOperacion(venta.getCondicionOperacion())
                .receptorNombre(venta.getReceptorNombre())
                .receptorTipoDocumento(venta.getReceptorTipoDocumento())
                .receptorNumDocumento(venta.getReceptorNumDocumento())
                .receptorNrc(venta.getReceptorNrc())
                .receptorCorreo(venta.getReceptorCorreo())
                .build();
    }

    public VentaResponse toResponse(
            Venta venta,
            List<VentaDetalleResponse> detalles
    ) {

        VentaResponse response = toResponse(venta);
        response.setDetalles(detalles);
        return response;
    }
}
