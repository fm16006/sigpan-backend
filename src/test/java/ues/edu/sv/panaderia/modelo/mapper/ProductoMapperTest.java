package ues.edu.sv.panaderia.modelo.mapper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductoMapperTest {

    private final ProductoMapper mapper = new ProductoMapper();

    @Test
    @DisplayName("Un producto con disponible en cero aparece como agotado")
    void agotadoCuandoDisponibleEsCero() {
        Producto producto = producto(BigDecimal.ZERO);

        ProductoResponse respuesta = mapper.toResponse(producto);

        assertEquals(0, respuesta.getDisponible());
        assertTrue(respuesta.getAgotado());
    }

    @Test
    @DisplayName("Un producto con existencias no aparece como agotado")
    void noAgotadoConExistencias() {
        Producto producto = producto(new BigDecimal("5"));

        ProductoResponse respuesta = mapper.toResponse(producto);

        assertEquals(5, respuesta.getDisponible());
        assertFalse(respuesta.getAgotado());
    }

    @Test
    @DisplayName("El mapeo con inventario explicito tambien marca el agotado")
    void agotadoConInventarioExplicito() {
        Producto producto = producto(new BigDecimal("3"));

        ProductoResponse respuesta = mapper.toResponse(producto,
                InventarioProducto.builder().cantidad(BigDecimal.ZERO).build());

        assertTrue(respuesta.getAgotado());
    }

    @Test
    @DisplayName("La ficha del producto se expone completa")
    void fichaCompleta() {
        Producto producto = producto(BigDecimal.ONE);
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

    private Producto producto(BigDecimal cantidad) {
        Producto producto = Producto.builder().id(1).nombre("Pan frances").precio(BigDecimal.ONE)
                .categoria(Categoria.builder().id(1).nombre("Pan").build()).build();
        producto.setInventario(InventarioProducto.builder().id(10).producto(producto)
                .cantidad(cantidad).build());
        return producto;
    }
}
