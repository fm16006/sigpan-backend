package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.response.CostoUnitarioResponse;
import ues.edu.sv.panaderia.modelo.dto.response.CostoUnitarioResponse.InsumoCosto;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.FormulaDetalle;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MovimientoInventario;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.repository.MovimientoInventarioRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Calcula el costo de una formula con el costo vigente de cada insumo
 * (costo final del ultimo movimiento de su inventario). Se recalcula en cada consulta.
 */
@Service
@RequiredArgsConstructor
public class CostoFormulaService {

    private final FormulaRepository formulaRepository;
    private final MovimientoInventarioRepository movimientoInventarioRepository;

    @Transactional(readOnly = true)
    public CostoUnitarioResponse calcularCostoUnitario(Integer formulaId) {

        Formula formula = formulaRepository.findById(formulaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La fórmula no existe"));

        return calcular(formula);
    }

    public CostoUnitarioResponse calcular(Formula formula) {

        if (formula.getCantidadProduccion() == null || formula.getCantidadProduccion().signum() <= 0) {
            throw new SolicitudInvalidaException(
                    "La cantidad producida de la fórmula '" + formula.getNombre() + "' debe ser mayor que cero");
        }

        List<InsumoCosto> insumos = new ArrayList<>();
        BigDecimal costoTotal = BigDecimal.ZERO;

        for (FormulaDetalle detalle : formula.getDetalles()) {

            MateriaPrima materia = detalle.getMateriaPrima();
            BigDecimal costoVigente = costoVigente(materia);
            BigDecimal subtotal = detalle.getCantidad().multiply(costoVigente);
            costoTotal = costoTotal.add(subtotal);

            insumos.add(InsumoCosto.builder()
                    .materiaPrimaId(materia.getId())
                    .nombre(materia.getNombre())
                    .unidadMedida(materia.getUnidadMedida())
                    .cantidad(detalle.getCantidad())
                    .costoPromedio(costoVigente)
                    .subtotal(subtotal)
                    .build());
        }

        return CostoUnitarioResponse.builder()
                .formulaId(formula.getId())
                .productoId(formula.getProducto().getId())
                .producto(formula.getProducto().getNombre())
                .cantidadProduccion(formula.getCantidadProduccion())
                .costoTotal(costoTotal)
                .costoUnitario(costoTotal.divide(formula.getCantidadProduccion(), 4, RoundingMode.HALF_UP))
                .insumos(insumos)
                .build();
    }

    private BigDecimal costoVigente(MateriaPrima materia) {

        InventarioMateriaPrima inventario = materia.getInventario();
        if (inventario == null) {
            return BigDecimal.ZERO;
        }

        return movimientoInventarioRepository
                .findLastMovimientoByInventarioId(inventario.getId(), PageRequest.of(0, 1))
                .stream()
                .findFirst()
                .map(MovimientoInventario::getCostoFinal)
                .orElse(BigDecimal.ZERO);
    }
}
