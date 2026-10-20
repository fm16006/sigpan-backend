package ues.edu.sv.panaderia.reportes;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.excepcion.ParametrosInvalidosException;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.OpcionParametro;
import ues.edu.sv.panaderia.reportes.modelo.ParametroReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametrosReporte;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Valida y tipa los parametros que llegan como texto contra el contrato del reporte.
 * Devuelve un mensaje en español por campo ({@link ParametrosInvalidosException}).
 */
@Component
@RequiredArgsConstructor
public class ValidadorParametros {

    private final ReportesProperties propiedades;

    public ParametrosReporte validar(DefinicionReporte definicion, Map<String, String> crudos) {

        Map<String, String> errores = new LinkedHashMap<>();
        Map<String, Object> valores = new HashMap<>();

        Set<String> conocidos = definicion.parametros().stream()
                .flatMap(p -> p.claveHasta() == null ? java.util.stream.Stream.of(p.clave())
                        : java.util.stream.Stream.of(p.clave(), p.claveHasta()))
                .collect(Collectors.toSet());
        crudos.keySet().stream().filter(clave -> !conocidos.contains(clave)).sorted()
                .forEach(clave -> errores.put(clave, "Parámetro no reconocido."));

        for (ParametroReporte parametro : definicion.parametros()) {
            switch (parametro.tipo()) {
                case RANGO_FECHAS -> validarRango(parametro, crudos, valores, errores);
                case FECHA -> {
                    LocalDate fecha = fecha(parametro.clave(), parametro.etiqueta(),
                            valorOPorDefecto(crudos, parametro.clave(), parametro.valorPorDefecto()), errores);
                    requerirSiHaceFalta(parametro, parametro.clave(), fecha != null, crudos, errores);
                    if (fecha != null) {
                        valores.put(parametro.clave(), fecha);
                    }
                }
                case ENTERO -> validarEntero(parametro, crudos, valores, errores);
                case LISTA -> validarLista(parametro, crudos, valores, errores);
                case BOOLEANO -> {
                    String texto = valorOPorDefecto(crudos, parametro.clave(), parametro.valorPorDefecto());
                    if (texto == null) {
                        valores.put(parametro.clave(), Boolean.FALSE);
                    } else if ("true".equalsIgnoreCase(texto) || "false".equalsIgnoreCase(texto)) {
                        valores.put(parametro.clave(), Boolean.valueOf(texto));
                    } else {
                        errores.put(parametro.clave(), parametro.etiqueta() + ": indicá verdadero o falso (true/false).");
                    }
                }
            }
        }

        if (!errores.isEmpty()) {
            throw new ParametrosInvalidosException(errores);
        }
        return new ParametrosReporte(valores);
    }

    private void validarRango(ParametroReporte p, Map<String, String> crudos, Map<String, Object> valores,
                              Map<String, String> errores) {

        String claveDesde = p.clave();
        String claveHasta = p.claveHasta();
        String textoDesde = valorOPorDefecto(crudos, claveDesde, p.valorPorDefecto());
        String textoHasta = valorOPorDefecto(crudos, claveHasta, p.hastaPorDefecto());

        LocalDate desde = fecha(claveDesde, "La fecha inicial", textoDesde, errores);
        LocalDate hasta = fecha(claveHasta, "La fecha final", textoHasta, errores);

        if (desde == null && !errores.containsKey(claveDesde) && (p.obligatorio() || hasta != null)) {
            errores.put(claveDesde, "Indicá la fecha inicial.");
        }
        if (hasta == null && !errores.containsKey(claveHasta) && (p.obligatorio() || desde != null)) {
            errores.put(claveHasta, "Indicá la fecha final.");
        }
        if (desde == null || hasta == null) {
            return;
        }
        if (desde.isAfter(hasta)) {
            errores.put(claveHasta, "La fecha final no puede ser anterior a la inicial.");
            return;
        }
        long dias = ChronoUnit.DAYS.between(desde, hasta) + 1;
        if (dias > propiedades.getDiasMaximosRango()) {
            errores.put(claveHasta, "El rango no puede superar " + propiedades.getDiasMaximosRango()
                    + " días (pediste " + dias + "). Acotá las fechas.");
            return;
        }
        valores.put(claveDesde, desde);
        valores.put(claveHasta, hasta);
    }

    private void validarEntero(ParametroReporte p, Map<String, String> crudos, Map<String, Object> valores,
                               Map<String, String> errores) {
        String texto = valorOPorDefecto(crudos, p.clave(), p.valorPorDefecto());
        if (texto == null) {
            requerirSiHaceFalta(p, p.clave(), false, crudos, errores);
            return;
        }
        try {
            int numero = Integer.parseInt(texto);
            if (p.minimo() != null && numero < p.minimo()) {
                errores.put(p.clave(), p.etiqueta() + " no puede ser menor que " + p.minimo() + ".");
            } else if (p.maximo() != null && numero > p.maximo()) {
                errores.put(p.clave(), p.etiqueta() + " no puede ser mayor que " + p.maximo() + ".");
            } else {
                valores.put(p.clave(), numero);
            }
        } catch (NumberFormatException e) {
            errores.put(p.clave(), p.etiqueta() + " debe ser un número entero.");
        }
    }

    private void validarLista(ParametroReporte p, Map<String, String> crudos, Map<String, Object> valores,
                              Map<String, String> errores) {
        String texto = valorOPorDefecto(crudos, p.clave(), p.valorPorDefecto());
        if (texto == null) {
            requerirSiHaceFalta(p, p.clave(), false, crudos, errores);
            return;
        }
        boolean valida = p.opciones().stream().map(OpcionParametro::valor).anyMatch(texto::equals);
        if (valida) {
            valores.put(p.clave(), texto);
        } else {
            errores.put(p.clave(), p.etiqueta() + ": la opción elegida no es válida.");
        }
    }

    private void requerirSiHaceFalta(ParametroReporte p, String clave, boolean hayValor,
                                     Map<String, String> crudos, Map<String, String> errores) {
        if (p.obligatorio() && !hayValor && !errores.containsKey(clave)) {
            errores.put(clave, p.etiqueta() + " es obligatorio.");
        }
    }

    private LocalDate fecha(String clave, String etiqueta, String texto, Map<String, String> errores) {
        if (texto == null) {
            return null;
        }
        try {
            return LocalDate.parse(texto);
        } catch (DateTimeParseException e) {
            errores.put(clave, etiqueta + " no es una fecha válida (formato AAAA-MM-DD).");
            return null;
        }
    }

    private String valorOPorDefecto(Map<String, String> crudos, String clave, String porDefecto) {
        String valor = crudos.get(clave);
        if (valor == null || valor.isBlank()) {
            return porDefecto == null || porDefecto.isBlank() ? null : porDefecto;
        }
        return valor.trim();
    }
}
