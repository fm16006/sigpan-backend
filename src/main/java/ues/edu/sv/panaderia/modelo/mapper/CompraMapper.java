package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.response.CompraItemResponse;
import ues.edu.sv.panaderia.modelo.dto.response.CompraLineaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.CompraResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ProveedorResponse;
import ues.edu.sv.panaderia.modelo.entity.Compra;
import ues.edu.sv.panaderia.modelo.entity.CompraDetalle;
import ues.edu.sv.panaderia.modelo.entity.Proveedor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Component
public class CompraMapper {

    public CompraResponse toResponse(Compra compra, boolean conLineas) {

        return CompraResponse.builder()
                .id(compra.getId())
                .proveedorId(compra.getProveedor().getId())
                .proveedor(compra.getProveedor().getNombre())
                .tipoDocumento(compra.getTipoDocumento())
                .numeroDocumento(compra.getNumeroDocumento())
                .fecha(compra.getFecha())
                .total(compra.getTotal())
                .creadaEn(compra.getCreadaEn())
                .totalLineas(compra.getLineas().size())
                .lineas(conLineas ? compra.getLineas().stream().map(this::toLinea).toList() : List.of())
                .build();
    }

    public CompraLineaResponse toLinea(CompraDetalle detalle) {

        boolean esInsumo = detalle.getMateriaPrima() != null;

        return CompraLineaResponse.builder()
                .id(detalle.getId())
                .materiaPrimaId(esInsumo ? detalle.getMateriaPrima().getId() : null)
                .productoId(esInsumo ? null : detalle.getProducto().getId())
                .item(esInsumo ? detalle.getMateriaPrima().getNombre() : detalle.getProducto().getNombre())
                .unidad(esInsumo ? detalle.getMateriaPrima().getUnidadMedida() : detalle.getProducto().getUnidadVenta())
                .cantidad(detalle.getCantidad())
                .costoUnitario(detalle.getCostoUnitario())
                .subtotal(subtotal(detalle))
                .lote(detalle.getLote())
                .fechaVencimiento(detalle.getFechaVencimiento())
                .unidadCompra(detalle.getUnidad())
                .cantidadCompra(detalle.getCantidadUnidad())
                .build();
    }

    public CompraItemResponse toItem(CompraDetalle detalle) {

        Compra compra = detalle.getCompra();

        return CompraItemResponse.builder()
                .compraId(compra.getId())
                .fecha(compra.getFecha())
                .proveedorId(compra.getProveedor().getId())
                .proveedor(compra.getProveedor().getNombre())
                .tipoDocumento(compra.getTipoDocumento())
                .numeroDocumento(compra.getNumeroDocumento())
                .cantidad(detalle.getCantidad())
                .costoUnitario(detalle.getCostoUnitario())
                .subtotal(subtotal(detalle))
                .build();
    }

    public ProveedorResponse toResponse(Proveedor proveedor, Long compras, LocalDate ultimaCompra) {

        return ProveedorResponse.builder()
                .id(proveedor.getId())
                .nombre(proveedor.getNombre())
                .contacto(proveedor.getContacto())
                .telefono(proveedor.getTelefono())
                .email(proveedor.getEmail())
                .nit(proveedor.getNit())
                .activo(proveedor.getActivo())
                .compras(compras)
                .ultimaCompra(ultimaCompra)
                .build();
    }

    public static BigDecimal subtotal(CompraDetalle detalle) {
        return detalle.subtotal().setScale(2, RoundingMode.HALF_UP);
    }
}
