package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.response.TrasladoLineaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.TrasladoResponse;
import ues.edu.sv.panaderia.modelo.entity.Traslado;
import ues.edu.sv.panaderia.modelo.entity.TrasladoDetalle;

import java.math.RoundingMode;
import java.util.List;

@Component
public class TrasladoMapper {

    public static final String MATERIA_PRIMA = "MATERIA_PRIMA";
    public static final String PRODUCTO = "PRODUCTO";

    public TrasladoResponse toResponse(Traslado traslado, boolean conLineas) {

        return TrasladoResponse.builder()
                .id(traslado.getId())
                .documento(traslado.getDocumento())
                .sucursalOrigenId(traslado.getSucursalOrigen().getId())
                .sucursalOrigen(traslado.getSucursalOrigen().getNombre())
                .sucursalDestinoId(traslado.getSucursalDestino().getId())
                .sucursalDestino(traslado.getSucursalDestino().getNombre())
                .fecha(traslado.getFecha())
                .nota(traslado.getNota())
                .usuarioId(traslado.getUsuario() == null ? null : traslado.getUsuario().getId())
                .usuario(traslado.getUsuario() == null ? null : traslado.getUsuario().getNombre())
                .creado(traslado.getCreado())
                .totalLineas(traslado.getLineas().size())
                .lineas(conLineas ? traslado.getLineas().stream().map(this::toLinea).toList() : List.of())
                .build();
    }

    public TrasladoLineaResponse toLinea(TrasladoDetalle detalle) {

        boolean esInsumo = detalle.getMateriaPrima() != null;

        return TrasladoLineaResponse.builder()
                .id(detalle.getId())
                .tipo(esInsumo ? MATERIA_PRIMA : PRODUCTO)
                .materiaPrimaId(esInsumo ? detalle.getMateriaPrima().getId() : null)
                .productoId(esInsumo ? null : detalle.getProducto().getId())
                .item(esInsumo ? detalle.getMateriaPrima().getNombre() : detalle.getProducto().getNombre())
                .unidad(esInsumo ? detalle.getMateriaPrima().getUnidadMedida() : detalle.getProducto().getUnidadVenta())
                .cantidad(detalle.getCantidad())
                .costoUnitario(detalle.getCostoUnitario())
                .subtotal(detalle.getCantidad().multiply(detalle.getCostoUnitario()).setScale(2, RoundingMode.HALF_UP))
                .build();
    }
}
