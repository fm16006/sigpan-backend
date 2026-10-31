package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroVentaRequest;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Venta;

import java.util.UUID;
import java.util.function.Function;

/** HU-36: identificacion DTE de la venta (tipo, numero de control, codigo de generacion y receptor). */
final class DocumentoDte {

    static final String CONSUMIDOR_FINAL = "01";
    static final String CREDITO_FISCAL = "03";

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
                .receptorCorreo(limpio(request.getReceptorCorreo()));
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
