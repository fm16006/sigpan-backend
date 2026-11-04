package ues.edu.sv.panaderia.modelo.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VentaResponse {

    private Integer id;

    private Integer usuarioId;

    private String usuario;

    /** Nulo en los pedidos en linea. */
    private Integer cajaId;

    private String caja;

    private String tipo;

    private String estado;

    private LocalDateTime fecha;

    private BigDecimal subtotal;

    private BigDecimal descuento;

    /** Total a pagar (incluye el IVA). */
    private BigDecimal total;

    /** Configuracion y desglose del IVA guardados con la venta; no cambian si la empresa cambia su configuracion. */
    private Boolean aplicaIva;

    private Boolean ivaIncluido;

    private BigDecimal tasaIvaAplicada;

    private BigDecimal ventasGravadas;

    private BigDecimal ventasExentas;

    private BigDecimal iva;

    private String metodoPago;

    private BigDecimal efectivoRecibido;

    private BigDecimal montoTarjeta;

    private BigDecimal cambio;

    private String modalidad;

    private LocalDateTime fechaProgramada;

    private String direccionEntrega;

    private String telefonoContacto;
    private Boolean encargo;
    private String motivoAnulacion;
    private java.time.LocalDateTime fechaAnulacion;

    /** HU-69: quien anulo y quien autorizo la anulacion; solo en la consulta de una venta. */
    private String anuladaPor;
    private String autorizadaPor;

    /** HU-68: turno de caja de la venta de mostrador. */
    private Integer turnoId;

    /** Estado al que avanza el pedido con un gesto; nulo si ya termino. */
    private String siguienteEstado;

    private String tipoDte;

    private String numeroControl;

    private String codigoGeneracion;

    private Integer condicionOperacion;

    private String receptorNombre;

    private String receptorTipoDocumento;

    private String receptorNumDocumento;

    private String receptorNrc;

    private String receptorCorreo;

    /*
     * HU-36 (V43): resto de campos del esquema DTE. Se omiten si son nulos para que la venta registrada quepa
     * en la bitacora (logs.valor). La version, el ambiente, el modelo y el tipo de operacion son constantes
     * mientras no se transmita: se guardan en la venta pero no se exponen.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String receptorCodActividad;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String receptorDescActividad;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String receptorNombreComercial;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String receptorDepartamento;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String receptorMunicipio;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String receptorDireccion;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String receptorTelefono;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String totalLetras;

    /** Nulo (y omitido): el DTE no se transmite a Hacienda. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String selloRecepcion;

    private List<VentaDetalleResponse> detalles;

    private List<PedidoEstadoResponse> historial;
}
