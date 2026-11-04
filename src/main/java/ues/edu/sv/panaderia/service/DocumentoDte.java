package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroVentaRequest;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Venta;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** HU-36: identificacion DTE de la venta (tipo, numero de control, codigo de generacion y receptor). */
final class DocumentoDte {

    static final String CONSUMIDOR_FINAL = "01";
    static final String CREDITO_FISCAL = "03";

    /** CAT-011: todo lo que vende la panaderia son bienes. */
    static final int TIPO_ITEM_BIEN = 1;

    /** CAT-014: 59 unidad, 99 otra. */
    static final int UNIDAD = 59;
    static final int OTRA_UNIDAD = 99;

    /** Unidad de venta del producto (texto libre) a su codigo de CAT-014; lo que no se reconoce es "otra". */
    private static final Map<String, Integer> UNIDADES_DE_MEDIDA = Map.ofEntries(
            Map.entry("unidad", UNIDAD), Map.entry("unidades", UNIDAD),
            Map.entry("pieza", UNIDAD), Map.entry("piezas", UNIDAD),
            Map.entry("docena", 58), Map.entry("docenas", 58), Map.entry("ciento", 57),
            Map.entry("libra", 36), Map.entry("libras", 36), Map.entry("lb", 36),
            Map.entry("kilogramo", 34), Map.entry("kilogramos", 34), Map.entry("kg", 34),
            Map.entry("gramo", 39), Map.entry("gramos", 39), Map.entry("g", 39),
            Map.entry("onza", 38), Map.entry("onzas", 38), Map.entry("oz", 38),
            Map.entry("litro", 23), Map.entry("litros", 23),
            Map.entry("botella", 24), Map.entry("botellas", 24));

    private DocumentoDte() {
    }

    static void completar(Venta.VentaBuilder venta, RegistroVentaRequest request, Sucursal sucursal, Caja caja,
                          Function<String, Long> correlativo) {

        String tipo = request.getTipoDte() == null || request.getTipoDte().isBlank()
                ? CONSUMIDOR_FINAL : request.getTipoDte().trim();
        if (!CONSUMIDOR_FINAL.equals(tipo) && !CREDITO_FISCAL.equals(tipo)) {
            throw new SolicitudInvalidaException("Tipo de documento no válido: " + tipo + " (01 o 03).");
        }

        String nombre = limpio(request.getReceptorNombre());
        String documento = limpio(request.getReceptorNumDocumento());
        String nrc = limpio(request.getReceptorNrc());
        if (CREDITO_FISCAL.equals(tipo) && (nombre == null || documento == null || nrc == null)) {
            throw new SolicitudInvalidaException("El crédito fiscal necesita nombre, NIT y NRC del receptor.");
        }

        Long numero = correlativo.apply("seq_dte_" + tipo);
        venta.tipoDte(tipo)
                .numeroControl(numeroControl(tipo, sucursal, caja, numero == null ? 0 : numero))
                .codigoGeneracion(UUID.randomUUID().toString().toUpperCase())
                .condicionOperacion(1)
                .receptorNombre(nombre)
                .receptorTipoDocumento(documento == null ? null
                        : CREDITO_FISCAL.equals(tipo) ? "36" : valorODefecto(request.getReceptorTipoDocumento(), "13"))
                .receptorNumDocumento(documento)
                .receptorNrc(nrc)
                .receptorCorreo(limpio(request.getReceptorCorreo()))
                .receptorCodActividad(limpio(request.getReceptorCodActividad()))
                .receptorDescActividad(limpio(request.getReceptorDescActividad()))
                .receptorNombreComercial(limpio(request.getReceptorNombreComercial()))
                .receptorDepartamento(limpio(request.getReceptorDepartamento()))
                .receptorMunicipio(limpio(request.getReceptorMunicipio()))
                .receptorDireccion(limpio(request.getReceptorDireccion()))
                .receptorTelefono(limpio(request.getReceptorTelefono()))
                // No se transmite a Hacienda: ambiente de pruebas, transmision previa, operacion normal y sin sello.
                .versionDte(CREDITO_FISCAL.equals(tipo) ? 3 : 1)
                .ambiente("00")
                .tipoModelo(1)
                .tipoOperacion(1)
                .selloRecepcion(null);
    }

    /** Codigo CAT-014 de la unidad de venta del producto; sin unidad se vende por unidad. */
    static int unidadDeMedida(String unidadVenta) {

        String unidad = limpio(unidadVenta);
        return unidad == null ? UNIDAD : UNIDADES_DE_MEDIDA.getOrDefault(unidad.toLowerCase(Locale.ROOT), OTRA_UNIDAD);
    }

    /** DTE-01-M001P001-000000000000001 */
    static String numeroControl(String tipo, Sucursal sucursal, Caja caja, long numero) {

        return "DTE-%s-M%03dP%03d-%015d".formatted(tipo, sucursal.getId() == null ? 0 : sucursal.getId(),
                caja == null || caja.getId() == null ? 0 : caja.getId(), numero);
    }

    private static String valorODefecto(String valor, String defecto) {
        return limpio(valor) == null ? defecto : valor.trim();
    }

    private static String limpio(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
