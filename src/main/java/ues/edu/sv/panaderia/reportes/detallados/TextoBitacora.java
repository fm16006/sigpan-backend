package ues.edu.sv.panaderia.reportes.detallados;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;

import java.math.BigDecimal;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;

/**
 * Convierte el valor guardado en la bitácora (JSON) en el mismo texto que muestra la pantalla de bitácora
 * ({@code formatearValor} de {@code features/audit/audit-format.ts}): vacío o nulo = "—"; si no es JSON válido, el
 * texto tal cual; una lista une sus elementos con ", " y un objeto se escribe "clave: valor; clave: valor".
 */
final class TextoBitacora {

    static final String VACIO = "—";

    /** Estricto como JSON.parse: "5 unidades" no es JSON (por defecto Jackson ignoraria lo que sobra). */
    private static final ObjectReader JSON = new ObjectMapper()
            .readerFor(JsonNode.class).with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    private TextoBitacora() {
    }

    static String formatear(String valor) {

        if (valor == null || valor.isBlank()) {
            return VACIO;
        }
        try {
            return formatear(JSON.readTree(valor));
        } catch (Exception e) {
            return valor;
        }
    }

    private static String formatear(JsonNode dato) {

        if (dato == null || dato.isNull() || dato.isMissingNode()) {
            return VACIO;
        }
        if (dato.isArray()) {
            StringJoiner unidos = new StringJoiner(", ");
            dato.forEach(elemento -> unidos.add(formatear(elemento)));
            return unidos.toString();
        }
        if (dato.isObject()) {
            StringJoiner unidos = new StringJoiner("; ");
            Iterator<Map.Entry<String, JsonNode>> campos = dato.fields();
            while (campos.hasNext()) {
                Map.Entry<String, JsonNode> campo = campos.next();
                unidos.add(campo.getKey() + ": " + formatear(campo.getValue()));
            }
            return unidos.toString();
        }
        if (dato.isNumber()) {
            // Como JavaScript: 10.50 se lee 10.5 y 100 se lee 100.
            return new BigDecimal(dato.asText()).stripTrailingZeros().toPlainString();
        }
        return dato.asText();
    }

    /** Id del registro que se auditó: la propiedad "id" del JSON guardado (valor posterior; si no, el anterior). */
    static Optional<Long> idDelRegistro(String valorPosterior, String valorAnterior) {

        for (String valor : new String[]{valorPosterior, valorAnterior}) {
            if (valor == null || valor.isBlank()) {
                continue;
            }
            try {
                JsonNode raiz = JSON.readTree(valor);
                if (raiz != null && raiz.isObject() && raiz.path("id").canConvertToLong() && raiz.path("id").isIntegralNumber()) {
                    return Optional.of(raiz.path("id").asLong());
                }
            } catch (Exception e) {
                // no es JSON: no hay id que extraer
            }
        }
        return Optional.empty();
    }
}
