package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.response.ExplosionMaterialesResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ExplosionMaterialesResponse.InsumoExplosion;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.repository.FormulaRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Calcula los insumos necesarios para un factor de escala de la formula.
 *
 * Cantidad requerida = cantidadDetalle x factor x (1 + porcentajeMerma / 100),
 * redondeada a 3 decimales hacia arriba para no faltar material (DD-11).
 *
 * El factor se maneja como fraccion (numerador / denominador) y se divide una sola vez al
 * final: redondear antes el factor (p. ej. 2/3) deja residuos como 2.0000000001 que el
 * redondeo hacia arriba convierte en 2.001.
 */
@Service
@RequiredArgsConstructor
public class ExplosionMaterialesService {

    private static final BigDecimal CIEN = new BigDecimal("100");
    private static final int ESCALA_CANTIDAD = 3;

    private final FormulaRepository formulaRepository;
    private final InventarioSucursalService inventarioSucursalService;

    /**
     * Explosion para la consulta: la cantidad a producir se convierte en factor sobre la formula y se
     * compara cada insumo contra su existencia.
     */
    @Transactional(readOnly = true)
    public ExplosionMaterialesResponse explosionar(Integer productoId, BigDecimal cantidadAProducir) {

        if (cantidadAProducir == null || cantidadAProducir.signum() <= 0) {
            throw new SolicitudInvalidaException("La cantidad a producir debe ser mayor que cero");
        }

        Formula formula = formulaRepository.findByProductoId(productoId)
                .filter(f -> Boolean.TRUE.equals(f.getActivo()))
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto no tiene una fórmula activa"));

        if (formula.getDetalles().isEmpty()) {
            throw new SolicitudInvalidaException("La fórmula '" + formula.getNombre() + "' no tiene insumos");
        }

        if (formula.getCantidadProduccion() == null || formula.getCantidadProduccion().signum() <= 0) {
            throw new SolicitudInvalidaException(
                    "La cantidad producida de la fórmula '" + formula.getNombre() + "' debe ser mayor que cero");
        }

        // factor = cantidadAProducir / rendimiento del lote
        List<InsumoExplosion> insumos = calcular(formula, cantidadAProducir, formula.getCantidadProduccion()).stream()
                .map(this::insumoConExistencia)
                .toList();

        return ExplosionMaterialesResponse.builder()
                .formulaId(formula.getId())
                .productoId(formula.getProducto().getId())
                .producto(formula.getProducto().getNombre())
                .cantidadAProducir(cantidadAProducir)
                .cantidadProduccion(formula.getCantidadProduccion())
                .porcentajeMerma(porcentajeMermaDe(formula))
                .insumos(insumos)
                .alcanza(insumos.stream().allMatch(InsumoExplosion::isSuficiente))
                .build();
    }

    /**
     * DEF-23: vista previa de una orden ya confirmada: su formula (la de la version con que se confirmo) por sus
     * lotes, contra la existencia de hoy. Las cantidades son las mismas que descargara al terminar.
     */
    @Transactional(readOnly = true)
    public ExplosionMaterialesResponse explosionarOrden(Formula formula, BigDecimal lotes) {

        List<InsumoExplosion> insumos = calcular(formula, lotes).stream()
                .map(this::insumoConExistencia)
                .toList();

        return ExplosionMaterialesResponse.builder()
                .formulaId(formula.getId())
                .productoId(formula.getProducto().getId())
                .producto(formula.getProducto().getNombre())
                .cantidadAProducir(formula.getCantidadProduccion() == null ? null
                        : formula.getCantidadProduccion().multiply(lotes))
                .cantidadProduccion(formula.getCantidadProduccion())
                .porcentajeMerma(porcentajeMermaDe(formula))
                .insumos(insumos)
                .alcanza(insumos.stream().allMatch(InsumoExplosion::isSuficiente))
                .build();
    }

    /**
     * Insumos requeridos para escalar la formula por el factor indicado.
     * Lo usa tambien la produccion: factor = numero de lotes.
     */
    public List<InsumoRequerido> calcular(Formula formula, BigDecimal factor) {
        return calcular(formula, factor, BigDecimal.ONE);
    }

    private List<InsumoRequerido> calcular(Formula formula, BigDecimal numerador, BigDecimal denominador) {

        // (1 + merma/100) como fraccion: (100 + merma) / 100
        BigDecimal mermaNumerador = CIEN.add(porcentajeMermaDe(formula));
        BigDecimal mermaDenominador = denominador.multiply(CIEN);

        return formula.getDetalles().stream()
                .map(detalle -> {
                    BigDecimal escalado = detalle.getCantidad().multiply(numerador);
                    return new InsumoRequerido(
                            detalle.getMateriaPrima(),
                            escalado.divide(denominador, ESCALA_CANTIDAD, RoundingMode.UP),
                            escalado.multiply(mermaNumerador)
                                    .divide(mermaDenominador, ESCALA_CANTIDAD, RoundingMode.UP));
                })
                .toList();
    }

    private InsumoExplosion insumoConExistencia(InsumoRequerido requerido) {

        MateriaPrima materia = requerido.materiaPrima();
        BigDecimal existencia = inventarioSucursalService.existenciaMateria(materia.getId());

        return InsumoExplosion.builder()
                .materiaPrimaId(materia.getId())
                .nombre(materia.getNombre())
                .unidadMedida(materia.getUnidadMedida())
                .cantidadFormula(requerido.cantidadFormula())
                .cantidadRequerida(requerido.cantidadRequerida())
                .existencia(existencia)
                .suficiente(existencia.compareTo(requerido.cantidadRequerida()) >= 0)
                .build();
    }

    private BigDecimal porcentajeMermaDe(Formula formula) {

        return formula.getPorcentajeMerma() == null ? BigDecimal.ZERO : formula.getPorcentajeMerma();
    }

    /** Insumo de la formula escalado: cantidad sin merma y cantidad requerida con merma. */
    public record InsumoRequerido(MateriaPrima materiaPrima, BigDecimal cantidadFormula,
                                  BigDecimal cantidadRequerida) {
    }
}
