package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.request.VentaDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.response.VentaDetalleResponse;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;
import ues.edu.sv.panaderia.modelo.mapper.VentaDetalleMapper;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.VentaDetalleRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class VentaDetalleService {

    private final VentaDetalleRepository detalleRepository;
    private final VentaRepository ventaRepository;
    private final ProductoRepository productoRepository;
    private final VentaDetalleMapper detalleMapper;

    @Transactional
    public VentaDetalleResponse crear(
            VentaDetalleRequest request
    ) {

        Venta venta = ventaRepository.findById(
                request.getVentaId()
        ).orElseThrow(() ->
                new RuntimeException("La venta no existe"));

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() ->
                new RuntimeException("El producto no existe"));

        if (request.getCantidad() <= 0) {
            throw new RuntimeException(
                    "La cantidad debe ser mayor que cero"
            );
        }

        VentaDetalle detalle = detalleMapper.toEntity(
                request,
                venta,
                producto
        );

        BigDecimal subtotal = producto.getPrecio()
                .multiply(
                        BigDecimal.valueOf(request.getCantidad())
                );

        detalle.setSubtotal(subtotal);
        detalle.setDescuento(BigDecimal.ZERO);

        detalle = detalleRepository.save(detalle);

        recalcularVenta(venta);

        return detalleMapper.toResponse(detalle);
    }

    @Transactional(readOnly = true)
    public List<VentaDetalleResponse> listar() {

        return detalleRepository.findAll()
                .stream()
                .map(detalleMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public VentaDetalleResponse buscarPorId(Integer id) {

        VentaDetalle detalle = detalleRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException(
                                "El detalle no existe"));

        return detalleMapper.toResponse(detalle);
    }

    @Transactional(readOnly = true)
    public List<VentaDetalleResponse> listarPorVenta(
            Integer ventaId
    ) {

        return detalleRepository.findByVentaId(ventaId)
                .stream()
                .map(detalleMapper::toResponse)
                .toList();
    }

    @Transactional
    public VentaDetalleResponse actualizar(
            Integer id,
            VentaDetalleRequest request
    ) {

        VentaDetalle detalle = detalleRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException(
                                "El detalle no existe"));

        if (request.getCantidad() <= 0) {
            throw new RuntimeException(
                    "La cantidad debe ser mayor que cero"
            );
        }

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() ->
                new RuntimeException("El producto no existe"));

        detalle.setProducto(producto);
        detalle.setCantidad(request.getCantidad());
        detalle.setPrecio(producto.getPrecio());

        BigDecimal subtotal = producto.getPrecio()
                .multiply(
                        BigDecimal.valueOf(request.getCantidad())
                );

        detalle.setSubtotal(subtotal);

        detalle = detalleRepository.save(detalle);

        recalcularVenta(detalle.getVenta());

        return detalleMapper.toResponse(detalle);
    }

    @Transactional
    public void eliminar(Integer id) {

        VentaDetalle detalle = detalleRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException(
                                "El detalle no existe"));

        Venta venta = detalle.getVenta();

        detalleRepository.delete(detalle);

        recalcularVenta(venta);
    }

    private void recalcularVenta(Venta venta) {

        List<VentaDetalle> detalles =
                detalleRepository.findByVentaId(venta.getId());

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuento = BigDecimal.ZERO;

        for (VentaDetalle detalle : detalles) {

            if (detalle.getSubtotal() != null) {
                subtotal = subtotal.add(
                        detalle.getSubtotal()
                );
            }

            if (detalle.getDescuento() != null) {
                descuento = descuento.add(
                        detalle.getDescuento()
                );
            }
        }

        venta.setSubtotal(subtotal);
        venta.setDescuento(descuento);
        venta.setTotal(subtotal.subtract(descuento));

        ventaRepository.save(venta);
    }
}
