package ues.edu.sv.panaderia.modelo.mapper;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.TurnoCaja;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VentaMapperTest {

    /** Como el ObjectMapper de Spring Boot: fechas ISO. */
    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private final VentaMapper mapper = new VentaMapper();

    @Test
    @DisplayName("HU-36: la respuesta trae los campos DTE de V43 y omite los nulos, como el sello de recepcion")
    void respuestaConCamposDte() throws Exception {
        VentaResponse respuesta = mapper.toResponse(creditoFiscal());

        assertEquals("Calle Arce 123, Colonia Escalón, San Salvador", respuesta.getReceptorDireccion());
        assertEquals("2222-3333", respuesta.getReceptorTelefono());
        assertEquals("QUINCE 50/100 DÓLARES", respuesta.getTotalLetras());
        assertNull(respuesta.getSelloRecepcion());
        assertFalse(json.writeValueAsString(respuesta).contains("selloRecepcion"));
    }

    @Test
    @DisplayName("HU-36: una venta anterior a V43 calcula su total en letras al consultarla")
    void totalEnLetrasDeVentaAnterior() {
        Venta anterior = creditoFiscal();
        anterior.setTotalLetras(null);
        anterior.setTotal(new BigDecimal("12.50"));

        assertEquals("DOCE 50/100 DÓLARES", mapper.toResponse(anterior).getTotalLetras());
    }

    @Test
    @DisplayName("HU-36: la bitacora guarda la venta sin los datos DTE de V43: el registro no crece con ellos")
    void bitacoraSinCamposDte() throws Exception {
        Venta completa = creditoFiscal();
        Venta sinV43 = creditoFiscal();
        sinV43.setReceptorCodActividad(null);
        sinV43.setReceptorDescActividad(null);
        sinV43.setReceptorNombreComercial(null);
        sinV43.setReceptorDepartamento(null);
        sinV43.setReceptorMunicipio(null);
        sinV43.setReceptorDireccion(null);
        sinV43.setReceptorTelefono(null);
        sinV43.setTotalLetras(null);

        String registro = json.writeValueAsString(mapper.paraBitacora(completa));

        assertEquals(json.writeValueAsString(mapper.paraBitacora(sinV43)), registro);
        assertTrue(registro.contains("DTE-03-M001P010-000000000000015"));
        for (String campo : new String[]{"receptorCodActividad", "receptorDescActividad", "receptorNombreComercial",
                "receptorDepartamento", "receptorMunicipio", "receptorDireccion", "receptorTelefono", "totalLetras",
                "selloRecepcion"}) {
            assertFalse(registro.contains(campo), campo);
        }
    }

    @Test
    @DisplayName("HU-36: una venta de consumidor final con su total en letras cabe en logs.valor (1000)")
    void consumidorFinalCabeEnBitacora() throws Exception {
        Venta ticket = creditoFiscal();
        ticket.setTipoDte("01");
        ticket.setReceptorNombre(null);
        ticket.setReceptorTipoDocumento(null);
        ticket.setReceptorNumDocumento(null);
        ticket.setReceptorNrc(null);
        ticket.setReceptorCorreo(null);

        String registro = json.writeValueAsString(mapper.paraBitacora(ticket));

        assertTrue(registro.length() <= 1000, "largo " + registro.length());
    }

    private static Venta creditoFiscal() {
        return Venta.builder().id(123456).usuario(Usuario.builder().id(7).nombre("Cajera de Integración Sucursal")
                        .build())
                .sucursal(Sucursal.builder().id(1).build()).caja(Caja.builder().id(10).nombre("Caja 01").build())
                .turno(TurnoCaja.builder().id(5).build()).tipo("MOSTRADOR").estado("COMPLETADA")
                .fecha(LocalDateTime.of(2026, 11, 4, 9, 15, 30, 123_456_789))
                .subtotal(new BigDecimal("15.50")).descuento(new BigDecimal("0.00")).total(new BigDecimal("15.50"))
                .ventasGravadas(new BigDecimal("13.72")).ventasExentas(new BigDecimal("0.00"))
                .iva(new BigDecimal("1.78")).metodoPago("EFECTIVO").efectivoRecibido(new BigDecimal("20.00"))
                .cambio(new BigDecimal("4.50")).tipoDte("03").numeroControl("DTE-03-M001P010-000000000000015")
                .codigoGeneracion("0F1E2D3C-4B5A-4978-8695-A4B3C2D1E0F9").condicionOperacion(1)
                .receptorNombre("Distribuidora de Alimentos del Occidente, S.A. de C.V.")
                .receptorTipoDocumento("36").receptorNumDocumento("06141234567890").receptorNrc("1234567")
                .receptorCorreo("compras@distribuidora-occidente.com.sv")
                .versionDte(3).ambiente("00").tipoModelo(1).tipoOperacion(1)
                .receptorCodActividad("46302").receptorDescActividad("Venta al por mayor de productos alimenticios")
                .receptorNombreComercial("Distribuidora Occidente").receptorDepartamento("06")
                .receptorMunicipio("14").receptorDireccion("Calle Arce 123, Colonia Escalón, San Salvador")
                .receptorTelefono("2222-3333").totalLetras("QUINCE 50/100 DÓLARES").build();
    }
}
