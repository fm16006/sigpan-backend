package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.response.ExplosionMaterialesResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ExplosionMaterialesResponse.InsumoExplosion;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.FormulaDetalle;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.repository.FormulaRepository;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExplosionMaterialesServiceTest {

    @Mock
    private FormulaRepository formulaRepository;

    @Mock
    private InventarioSucursalService inventarioSucursalService;

    private static final int SUCURSAL = 1;

    private ExplosionMaterialesService service;

    private Producto producto;

    @BeforeEach
    void preparar() {
        service = new ExplosionMaterialesService(formulaRepository, inventarioSucursalService);
        lenient().when(inventarioSucursalService.existenciaMateria(anyInt(), eq(SUCURSAL)))
                .thenReturn(BigDecimal.ZERO);
        producto = Producto.builder().id(1).nombre("Pan frances").build();
    }

    @Test
    @DisplayName("Sin merma la cantidad escala linealmente con la cantidad a producir")
    void escaladoSinMerma() {
        Formula formula = formula(20, "0", insumo(5, "Harina", "kg", "2", "10"));
        when(formulaRepository.findByProductoId(1)).thenReturn(Optional.of(formula));

        ExplosionMaterialesResponse respuesta = explosionar(1, new BigDecimal("40"));

        InsumoExplosion harina = respuesta.getInsumos().get(0);
        assertEquals(0, new BigDecimal("4.000").compareTo(harina.getCantidadFormula()));
        assertEquals(0, new BigDecimal("4.000").compareTo(harina.getCantidadRequerida()));
    }

    @Test
    @DisplayName("La merma del 10 % aumenta la cantidad requerida")
    void escaladoConMerma() {
        Formula formula = formula(20, "10", insumo(5, "Harina", "kg", "2", "10"));
        when(formulaRepository.findByProductoId(1)).thenReturn(Optional.of(formula));

        ExplosionMaterialesResponse respuesta = explosionar(1, new BigDecimal("20"));

        InsumoExplosion harina = respuesta.getInsumos().get(0);
        assertEquals(0, new BigDecimal("2.000").compareTo(harina.getCantidadFormula()));
        assertEquals(0, new BigDecimal("2.200").compareTo(harina.getCantidadRequerida()));
        assertEquals(0, new BigDecimal("10").compareTo(respuesta.getPorcentajeMerma()));
    }

    @Test
    @DisplayName("La cantidad requerida se redondea hacia arriba a 3 decimales (decimales periodicos)")
    void redondeoHaciaArriba() {
        Formula formula = formula(3, "0", insumo(5, "Harina", "kg", "1", "10"));
        when(formulaRepository.findByProductoId(1)).thenReturn(Optional.of(formula));

        ExplosionMaterialesResponse respuesta = explosionar(1, new BigDecimal("1"));

        assertEquals(0, new BigDecimal("0.334").compareTo(respuesta.getInsumos().get(0).getCantidadRequerida()));
    }

    @Test
    @DisplayName("Un resultado exacto con factor periodico no sube de mas al redondear")
    void resultadoExactoNoSubeDeMas() {
        Formula formula = formula(3, "0", insumo(5, "Harina", "kg", "3", "10"));
        when(formulaRepository.findByProductoId(1)).thenReturn(Optional.of(formula));

        ExplosionMaterialesResponse respuesta = explosionar(1, new BigDecimal("1"));

        assertEquals(0, new BigDecimal("1.000").compareTo(respuesta.getInsumos().get(0).getCantidadRequerida()));
    }

    @Test
    @DisplayName("2/3 de una formula de 3 kg pide 2.000 kg, no 2.001 (division unica al final)")
    void factorPeriodicoSinResiduo() {
        Formula formula = formula(3, "0", insumo(5, "Harina", "kg", "3", "10"));
        when(formulaRepository.findByProductoId(1)).thenReturn(Optional.of(formula));

        ExplosionMaterialesResponse respuesta = explosionar(1, new BigDecimal("2"));

        assertEquals(new BigDecimal("2.000"), respuesta.getInsumos().get(0).getCantidadRequerida());
    }

    @Test
    @DisplayName("Ejemplo de DD-11: rendimiento 3, 1 kg y 10 % de merma; 1 unidad pide 0.367 y un lote 1.100")
    void ejemploDd11() {
        Formula formula = formula(3, "10", insumo(5, "Harina", "kg", "1", "10"));
        when(formulaRepository.findByProductoId(1)).thenReturn(Optional.of(formula));

        ExplosionMaterialesResponse respuesta = explosionar(1, BigDecimal.ONE);

        assertEquals(new BigDecimal("0.367"), respuesta.getInsumos().get(0).getCantidadRequerida());
        assertEquals(new BigDecimal("1.100"),
                service.calcular(formula, BigDecimal.ONE).get(0).cantidadRequerida());
    }

    @Test
    @DisplayName("Indica la existencia y si cada insumo alcanza; alcanza solo si todos alcanzan")
    void existenciaYSuficiencia() {
        Formula formula = formula(20, "0",
                insumo(5, "Harina", "kg", "2", "10"),
                insumo(6, "Azucar", "kg", "1", "0.5"));
        when(formulaRepository.findByProductoId(1)).thenReturn(Optional.of(formula));

        ExplosionMaterialesResponse respuesta = explosionar(1, new BigDecimal("20"));

        InsumoExplosion harina = respuesta.getInsumos().get(0);
        InsumoExplosion azucar = respuesta.getInsumos().get(1);
        assertEquals(0, new BigDecimal("10").compareTo(harina.getExistencia()));
        assertTrue(harina.isSuficiente());
        assertEquals(0, new BigDecimal("0.5").compareTo(azucar.getExistencia()));
        assertFalse(azucar.isSuficiente());
        assertFalse(respuesta.isAlcanza());
    }

    @Test
    @DisplayName("Si todos los insumos alcanzan, la explosion indica alcanza")
    void todosAlcanzan() {
        Formula formula = formula(20, "0", insumo(5, "Harina", "kg", "2", "10"));
        when(formulaRepository.findByProductoId(1)).thenReturn(Optional.of(formula));

        assertTrue(explosionar(1, new BigDecimal("20")).isAlcanza());
    }

    @Test
    @DisplayName("Un insumo sin inventario en la sucursal tiene existencia 0 y no alcanza")
    void insumoSinInventario() {
        MateriaPrima sinInventario = MateriaPrima.builder().id(7).nombre("Sal").unidadMedida("kg").build();
        Formula formula = formula(20, "0");
        formula.getDetalles().add(FormulaDetalle.builder().formula(formula)
                .materiaPrima(sinInventario).cantidad(new BigDecimal("1")).unidadMedida("kg").build());
        when(formulaRepository.findByProductoId(1)).thenReturn(Optional.of(formula));

        ExplosionMaterialesResponse respuesta = explosionar(1, new BigDecimal("20"));

        InsumoExplosion sal = respuesta.getInsumos().get(0);
        assertEquals(0, BigDecimal.ZERO.compareTo(sal.getExistencia()));
        assertFalse(sal.isSuficiente());
        assertFalse(respuesta.isAlcanza());
    }

    @Test
    @DisplayName("Un producto sin formula responde 404")
    void sinFormula() {
        when(formulaRepository.findByProductoId(9)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> explosionar(9, new BigDecimal("10")));
    }

    @Test
    @DisplayName("Una formula inactiva responde 404")
    void formulaInactiva() {
        Formula formula = formula(20, "0", insumo(5, "Harina", "kg", "2", "10"));
        formula.setActivo(false);
        when(formulaRepository.findByProductoId(1)).thenReturn(Optional.of(formula));

        assertThrows(RecursoNoEncontradoException.class,
                () -> explosionar(1, new BigDecimal("10")));
    }

    @Test
    @DisplayName("Una cantidad cero se rechaza con 400")
    void cantidadCero() {
        assertThrows(SolicitudInvalidaException.class,
                () -> explosionar(1, BigDecimal.ZERO));
    }

    /** La existencia que se compara es la de la sucursal donde se produce. */
    private ExplosionMaterialesResponse explosionar(Integer productoId, BigDecimal cantidad) {
        return service.explosionar(productoId, cantidad, SUCURSAL);
    }

    private Formula formula(int rendimiento, String merma, FormulaDetalle... detalles) {
        Formula formula = Formula.builder().id(2).nombre("Pan frances base").producto(producto)
                .cantidadProduccion(new BigDecimal(rendimiento))
                .porcentajeMerma(new BigDecimal(merma))
                .build();
        for (FormulaDetalle detalle : detalles) {
            formula.getDetalles().add(detalle);
        }
        return formula;
    }

    private FormulaDetalle insumo(Integer id, String nombre, String unidad, String cantidad, String existencia) {
        MateriaPrima materia = MateriaPrima.builder().id(id).nombre(nombre).unidadMedida(unidad).build();
        lenient().when(inventarioSucursalService.existenciaMateria(id, SUCURSAL))
                .thenReturn(new BigDecimal(existencia));
        return FormulaDetalle.builder().materiaPrima(materia)
                .cantidad(new BigDecimal(cantidad)).unidadMedida(unidad).build();
    }
}
