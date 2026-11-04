package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.EstadosPedido;
import ues.edu.sv.panaderia.modelo.dto.response.VentaDetalleResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.service.TotalEnLetras;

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
                .receptorCodActividad(venta.getReceptorCodActividad())
                .receptorDescActividad(venta.getReceptorDescActividad())
                .receptorNombreComercial(venta.getReceptorNombreComercial())
                .receptorDepartamento(venta.getReceptorDepartamento())
                .receptorMunicipio(venta.getReceptorMunicipio())
                .receptorDireccion(venta.getReceptorDireccion())
                .receptorTelefono(venta.getReceptorTelefono())
                // Las ventas anteriores a V43 no lo guardaron: se calcula con su total.
                .totalLetras(venta.getTotalLetras() != null ? venta.getTotalLetras()
                        : TotalEnLetras.de(venta.getTotal()))
                .selloRecepcion(venta.getSelloRecepcion())
                .build();
    }

    /**
     * La venta tal como se guarda en la bitacora: sin los datos DTE de V43 (direccion, actividad y telefono
     * del receptor, total en letras), que no hacen falta para auditar y no caben en logs.valor (1000).
     */
    public VentaResponse paraBitacora(Venta venta) {

        VentaResponse response = toResponse(venta);
        response.setReceptorCodActividad(null);
        response.setReceptorDescActividad(null);
        response.setReceptorNombreComercial(null);
        response.setReceptorDepartamento(null);
        response.setReceptorMunicipio(null);
        response.setReceptorDireccion(null);
        response.setReceptorTelefono(null);
        response.setTotalLetras(null);
        response.setSelloRecepcion(null);
        return response;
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
