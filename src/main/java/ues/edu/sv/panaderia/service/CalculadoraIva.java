package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.response.CotizacionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.LineaCotizadaResponse;
import ues.edu.sv.panaderia.modelo.entity.Empresa;
import ues.edu.sv.panaderia.repository.EmpresaRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Unico lugar donde se calcula el IVA (cotizacion, venta de mostrador y pedido en linea).
 *
 * <p>Parte del total de cada linea ya con descuentos, separa lineas gravadas y exentas y aplica la
 * configuracion de la empresa. BigDecimal escala 2, HALF_UP:</p>
 * <ul>
 *   <li>No aplica IVA: todo es exento/no sujeto, iva = 0, total = suma de lineas.</li>
 *   <li>Aplica e incluido: gravadas = gravado / (1 + tasa), iva = gravado - gravadas, total = suma de lineas.</li>
 *   <li>Aplica y no incluido: gravadas = gravado, iva = gravadas * tasa, total = gravadas + exentas + iva.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class CalculadoraIva {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private final EmpresaRepository empresaRepository;

    /** Configuracion del IVA. {@code tasa} es un porcentaje (13.00 = 13 %). */
    public record ConfiguracionIva(boolean aplicaIva, boolean ivaIncluido, BigDecimal tasa) {

        /** Lo que rige si aun no hay datos de empresa: IVA del 13 % incluido en el precio. */
        public static final ConfiguracionIva PREDETERMINADA =
                new ConfiguracionIva(true, true, new BigDecimal("13.00"));

        public static ConfiguracionIva de(Empresa empresa) {
            return new ConfiguracionIva(
                    !Boolean.FALSE.equals(empresa.getAplicaIva()),
                    !Boolean.FALSE.equals(empresa.getIvaIncluido()),
                    empresa.getTasaIva() == null ? PREDETERMINADA.tasa() : empresa.getTasaIva());
        }
    }

    /** Una linea ya con descuentos: lo que el cliente paga por ella segun el precio publicado. */
    public record LineaIva(BigDecimal total, boolean exenta) {
    }

    /** Resultado del calculo. {@code total} es el total a pagar y ya incluye el IVA. */
    public record DesgloseIva(boolean aplicaIva, boolean ivaIncluido, BigDecimal tasa,
                              BigDecimal ventasGravadas, BigDecimal ventasExentas, BigDecimal iva,
                              BigDecimal total) {
    }

    /** Configuracion vigente al momento de la llamada. */
    public ConfiguracionIva configuracionVigente() {
        return empresaRepository.findById(Empresa.ID_UNICO)
                .map(ConfiguracionIva::de)
                .orElse(ConfiguracionIva.PREDETERMINADA);
    }

    public static DesgloseIva calcular(ConfiguracionIva configuracion, List<LineaIva> lineas) {

        BigDecimal gravado = BigDecimal.ZERO;
        BigDecimal exento = BigDecimal.ZERO;
        for (LineaIva linea : lineas) {
            if (linea.exenta()) {
                exento = exento.add(linea.total());
            } else {
                gravado = gravado.add(linea.total());
            }
        }
        return calcular(configuracion, gravado, exento);
    }

    /** {@code totalGravado} y {@code totalExento} son sumas de lineas con precio publicado y descuentos aplicados. */
    public static DesgloseIva calcular(ConfiguracionIva configuracion, BigDecimal totalGravado, BigDecimal totalExento) {

        BigDecimal gravado = totalGravado.setScale(2, RoundingMode.HALF_UP);
        BigDecimal exento = totalExento.setScale(2, RoundingMode.HALF_UP);
        BigDecimal tasa = configuracion.tasa();

        if (!configuracion.aplicaIva()) {
            return new DesgloseIva(false, configuracion.ivaIncluido(), tasa,
                    BigDecimal.ZERO.setScale(2), gravado.add(exento), BigDecimal.ZERO.setScale(2), gravado.add(exento));
        }

        BigDecimal factor = tasa.divide(CIEN);

        if (configuracion.ivaIncluido()) {
            BigDecimal gravadas = gravado.divide(BigDecimal.ONE.add(factor), 2, RoundingMode.HALF_UP);
            return new DesgloseIva(true, true, tasa, gravadas, exento, gravado.subtract(gravadas), gravado.add(exento));
        }

        BigDecimal iva = gravado.multiply(factor).setScale(2, RoundingMode.HALF_UP);
        return new DesgloseIva(true, false, tasa, gravado, exento, iva, gravado.add(exento).add(iva));
    }

    /** Precio unitario sin IVA (4 decimales) de una linea, para el comprobante de credito fiscal. */
    public static BigDecimal precioSinIva(BigDecimal precio, boolean exento, boolean aplicaIva, boolean ivaIncluido,
                                          BigDecimal tasa) {
        if (exento || !aplicaIva || !ivaIncluido) {
            return precio.setScale(4, RoundingMode.HALF_UP);
        }
        return precio.divide(BigDecimal.ONE.add(tasa.divide(CIEN)), 4, RoundingMode.HALF_UP);
    }

    /**
     * Completa una cotizacion del motor de promociones con el desglose del IVA. {@code total} pasa a ser el
     * total a pagar (igual a la suma de lineas salvo que el IVA no vaya incluido).
     */
    public CotizacionResponse aplicar(CotizacionResponse cotizacion) {

        DesgloseIva desglose = calcular(configuracionVigente(), cotizacion.getLineas().stream()
                .map(l -> new LineaIva(l.getTotal(), Boolean.TRUE.equals(l.getExento())))
                .toList());

        cotizacion.setAplicaIva(desglose.aplicaIva());
        cotizacion.setIvaIncluido(desglose.ivaIncluido());
        cotizacion.setTasaIva(desglose.tasa());
        cotizacion.setVentasGravadas(desglose.ventasGravadas());
        cotizacion.setVentasExentas(desglose.ventasExentas());
        cotizacion.setIva(desglose.iva());
        cotizacion.setTotal(desglose.total());
        return cotizacion;
    }

    /** Suma de lineas despues de descuentos (lo que cuesta la canasta segun los precios publicados). */
    public static BigDecimal sumaLineas(List<LineaCotizadaResponse> lineas) {
        return lineas.stream().map(LineaCotizadaResponse::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
