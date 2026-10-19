package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.dto.response.CostoUnitarioResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.FormulaDetalle;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MovimientoInventario;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.repository.MovimientoInventarioRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CostoFormulaServiceTest {

    @Mock
    private FormulaRepository formulaRepository;

    @Mock
    private MovimientoInventarioRepository movimientoInventarioRepository;

    private CostoFormulaService service;

    private Producto producto;
    private Formula formula;

    @BeforeEach
    void preparar() {
        service = new CostoFormulaService(formulaRepository, movimientoInventarioRepository);

        producto = Producto.builder().id(1).nombre("Pan frances")
                .categoria(Categoria.builder().id(1).nombre("Pan").build()).build();
        formula = Formula.builder().id(2).nombre("Pan frances base").producto(producto)
                .cantidadProduccion(new BigDecimal("20")).build();
    }

    @Test
    @DisplayName("El costo unitario reparte el costo total de los insumos entre lo producido")
    void costoUnitarioNormal() {
        agregarInsumo(formula, materia(5, "Harina", 50), "2");
        agregarInsumo(formula, materia(6, "Azucar", 51), "1");

        when(movimientoInventarioRepository.findLastMovimientoByInventarioId(eq(50), any()))
                .thenReturn(List.of(movimiento("1.50")));
        when(movimientoInventarioRepository.findLastMovimientoByInventarioId(eq(51), any()))
                .thenReturn(List.of(movimiento("0.50")));
        when(formulaRepository.findById(2)).thenReturn(Optional.of(formula));

        CostoUnitarioResponse respuesta = service.calcularCostoUnitario(2);

        assertEquals(0, new BigDecimal("3.50").compareTo(respuesta.getCostoTotal()));
        assertEquals(0, new BigDecimal("0.1750").compareTo(respuesta.getCostoUnitario()));
        assertEquals(2, respuesta.getInsumos().size());
        assertEquals(0, new BigDecimal("3.00").compareTo(respuesta.getInsumos().get(0).getSubtotal()));
        assertEquals("kg", respuesta.getInsumos().get(0).getUnidadMedida());
        assertEquals(1, respuesta.getProductoId());
    }

    @Test
    @DisplayName("Un insumo sin movimientos ni inventario cuenta como costo cero")
    void insumoSinMovimientosCuestaCero() {
        agregarInsumo(formula, materia(5, "Harina", 50), "2");
        agregarInsumo(formula, materia(7, "Sal", 52), "1");
        agregarInsumo(formula, MateriaPrima.builder().id(8).nombre("Agua").unidadMedida("l").build(), "3");

        when(movimientoInventarioRepository.findLastMovimientoByInventarioId(eq(50), any()))
                .thenReturn(List.of(movimiento("2.00")));
        when(formulaRepository.findById(2)).thenReturn(Optional.of(formula));

        CostoUnitarioResponse respuesta = service.calcularCostoUnitario(2);

        assertEquals(0, new BigDecimal("4.00").compareTo(respuesta.getCostoTotal()));
        assertEquals(0, BigDecimal.ZERO.compareTo(respuesta.getInsumos().get(1).getCostoPromedio()));
        assertEquals(0, BigDecimal.ZERO.compareTo(respuesta.getInsumos().get(2).getSubtotal()));
    }

    @Test
    @DisplayName("Una formula inexistente responde 404")
    void formulaInexistente() {
        when(formulaRepository.findById(99)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.calcularCostoUnitario(99));
    }

    private void agregarInsumo(Formula formula, MateriaPrima materia, String cantidad) {
        formula.getDetalles().add(FormulaDetalle.builder().formula(formula)
                .materiaPrima(materia).cantidad(new BigDecimal(cantidad)).build());
    }

    private MateriaPrima materia(Integer id, String nombre, Integer inventarioId) {
        MateriaPrima materia = MateriaPrima.builder().id(id).nombre(nombre).unidadMedida("kg").build();
        materia.setInventario(InventarioMateriaPrima.builder().id(inventarioId)
                .materiaPrima(materia).cantidad(BigDecimal.TEN).build());
        return materia;
    }

    private MovimientoInventario movimiento(String costoFinal) {
        return MovimientoInventario.builder().costoFinal(new BigDecimal(costoFinal)).build();
    }
}
