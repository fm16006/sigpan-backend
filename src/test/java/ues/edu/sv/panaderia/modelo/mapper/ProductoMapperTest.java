package ues.edu.sv.panaderia.modelo.mapper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductoMapperTest {

    private final ProductoMapper mapper = new ProductoMapper();

    @Test
    @DisplayName("Un producto con disponible en cero aparece como agotado")
    void agotadoCuandoDisponibleEsCero() {
        Producto producto = producto();

        ProductoResponse respuesta = mapper.toResponse(producto, BigDecimal.ZERO, 1);

        assertEquals(0, respuesta.getDisponible());
        assertTrue(respuesta.getAgotado());
    }

    @Test
    @DisplayName("Un producto con existencias no aparece como agotado")
    void noAgotadoConExistencias() {
        Producto producto = producto();

        ProductoResponse respuesta = mapper.toResponse(producto, new BigDecimal("5"), 1);

        assertEquals(5, respuesta.getDisponible());
        assertEquals(1, respuesta.getSucursalId());
        assertFalse(respuesta.getAgotado());
    }

    @Test
    @DisplayName("El mapeo con inventario explicito tambien marca el agotado")
    void agotadoConInventarioExplicito() {
        Producto producto = producto();

        ProductoResponse respuesta = mapper.toResponse(producto,
                InventarioProducto.builder().cantidad(BigDecimal.ZERO)
                        .sucursal(Sucursal.builder().id(2).nombre("Norte").build()).build());
        assertEquals(2, respuesta.getSucursalId());

        assertTrue(respuesta.getAgotado());
    }

    @Test
    @DisplayName("La ficha del producto se expone completa")
    void fichaCompleta() {
        Producto producto = producto();
        producto.setCodigo("PROD-0001");
        producto.setUnidadVenta("docena");
        producto.setAlergenos("gluten, huevo");
        producto.setEspecialidad(ues.edu.sv.panaderia.config.Especialidad.REPOSTERIA);

        ProductoResponse respuesta = mapper.toResponse(producto);

        assertEquals("PROD-0001", respuesta.getCodigo());
        assertEquals("docena", respuesta.getUnidadVenta());
        assertEquals("gluten, huevo", respuesta.getAlergenos());
        assertEquals(ues.edu.sv.panaderia.config.Especialidad.REPOSTERIA, respuesta.getEspecialidad());
    }

    private Producto producto() {
        return Producto.builder().id(1).nombre("Pan frances").precio(BigDecimal.ONE)
                .categoria(Categoria.builder().id(1).nombre("Pan").build()).build();
    }

    @Test
    @DisplayName("exentoIva: false al crear si no viene, se conserva al actualizar si no viene y se puede cambiar")
    void exentoIva() {
        var categoria = Categoria.builder().id(1).nombre("Pan").build();
        var request = ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest.builder()
                .codigo("P1").nombre("Pan").precio(BigDecimal.ONE).categoriaId(1).unidadVenta("unidad")
                .especialidad(ues.edu.sv.panaderia.config.Especialidad.PAN_DULCE).build();

        Producto creado = mapper.toEntity(request, categoria);
        assertFalse(creado.getExentoIva());
        assertFalse(mapper.toResponse(creado, BigDecimal.ONE, 1).getExentoIva());

        request.setExentoIva(true);
        mapper.updateEntity(creado, request, categoria);
        assertTrue(creado.getExentoIva());
        assertTrue(mapper.toResponse(creado, BigDecimal.ONE, 1).getExentoIva());

        request.setExentoIva(null);
        mapper.updateEntity(creado, request, categoria);
        assertTrue(creado.getExentoIva());

        request.setExentoIva(false);
        mapper.updateEntity(creado, request, categoria);
        assertFalse(creado.getExentoIva());
    }
}
