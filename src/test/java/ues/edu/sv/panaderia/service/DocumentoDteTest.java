package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroVentaRequest;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Venta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentoDteTest {

    private final Sucursal principal = Sucursal.builder().id(1).build();
    private final Caja caja = Caja.builder().id(2).build();

    @Test
    @DisplayName("consumidor final por defecto, con numero de control y codigo de generacion")
    void consumidorFinal() {
        Venta venta = completar(new RegistroVentaRequest(), 15L);

        assertEquals("01", venta.getTipoDte());
        assertEquals("DTE-01-M001P002-000000000000015", venta.getNumeroControl());
        assertEquals(31, venta.getNumeroControl().length());
        assertTrue(venta.getCodigoGeneracion().matches("[0-9A-F-]{36}"));
        assertEquals(1, venta.getCondicionOperacion());
        assertNull(venta.getReceptorTipoDocumento());
    }

    @Test
    @DisplayName("credito fiscal exige nombre, NIT y NRC y marca el documento como NIT")
    void creditoFiscal() {
        RegistroVentaRequest incompleto = new RegistroVentaRequest();
        incompleto.setTipoDte("03");
        incompleto.setReceptorNombre("Empresa S.A.");
        assertThrows(SolicitudInvalidaException.class, () -> completar(incompleto, 1L));

        RegistroVentaRequest completo = new RegistroVentaRequest();
        completo.setTipoDte("03");
        completo.setReceptorNombre(" Empresa S.A. ");
        completo.setReceptorNumDocumento("06141234567890");
        completo.setReceptorNrc("1234567");
        Venta venta = completar(completo, 3L);

        assertEquals("DTE-03-M001P002-000000000000003", venta.getNumeroControl());
        assertEquals("Empresa S.A.", venta.getReceptorNombre());
        assertEquals("36", venta.getReceptorTipoDocumento());
    }

    @Test
    @DisplayName("rechaza un tipo de documento desconocido")
    void tipoInvalido() {
        RegistroVentaRequest request = new RegistroVentaRequest();
        request.setTipoDte("99");
        assertThrows(SolicitudInvalidaException.class, () -> completar(request, 1L));
    }

    private Venta completar(RegistroVentaRequest request, Long numero) {
        Venta.VentaBuilder builder = Venta.builder();
        DocumentoDte.completar(builder, request, principal, caja, secuencia -> numero);
        return builder.build();
    }
}
