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

    @Test
    @DisplayName("V43: identificacion de un DTE no transmitido y sin sello de recepcion")
    void identificacionSinTransmitir() {
        Venta factura = completar(new RegistroVentaRequest(), 1L);
        assertEquals(1, factura.getVersionDte());
        assertEquals("00", factura.getAmbiente());
        assertEquals(1, factura.getTipoModelo());
        assertEquals(1, factura.getTipoOperacion());
        assertNull(factura.getSelloRecepcion());

        RegistroVentaRequest ccf = new RegistroVentaRequest();
        ccf.setTipoDte("03");
        ccf.setReceptorNombre("Empresa S.A.");
        ccf.setReceptorNumDocumento("06141234567890");
        ccf.setReceptorNrc("1234567");
        assertEquals(3, completar(ccf, 2L).getVersionDte());
    }

    @Test
    @DisplayName("V43: guarda limpios la actividad, la direccion y el telefono del receptor; vacios quedan nulos")
    void datosOpcionalesDelReceptor() {
        RegistroVentaRequest request = new RegistroVentaRequest();
        request.setTipoDte("03");
        request.setReceptorNombre("Empresa S.A.");
        request.setReceptorNumDocumento("06141234567890");
        request.setReceptorNrc("1234567");
        request.setReceptorCodActividad(" 10711 ");
        request.setReceptorDescActividad("Elaboración de pan");
        request.setReceptorNombreComercial("   ");
        request.setReceptorDepartamento("05");
        request.setReceptorMunicipio("11");
        request.setReceptorDireccion(" Colonia Escalón, San Salvador ");
        request.setReceptorTelefono("2222-3333");

        Venta venta = completar(request, 1L);

        assertEquals("10711", venta.getReceptorCodActividad());
        assertEquals("Elaboración de pan", venta.getReceptorDescActividad());
        assertNull(venta.getReceptorNombreComercial());
        assertEquals("05", venta.getReceptorDepartamento());
        assertEquals("11", venta.getReceptorMunicipio());
        assertEquals("Colonia Escalón, San Salvador", venta.getReceptorDireccion());
        assertEquals("2222-3333", venta.getReceptorTelefono());

        Venta sinDatos = completar(new RegistroVentaRequest(), 2L);
        assertNull(sinDatos.getReceptorDireccion());
        assertNull(sinDatos.getReceptorTelefono());
        assertNull(sinDatos.getReceptorCodActividad());
    }

    @Test
    @DisplayName("V43: la unidad de venta del producto se traduce a CAT-014; sin unidad es 59 y lo desconocido 99")
    void unidadDeMedida() {
        assertEquals(59, DocumentoDte.unidadDeMedida("unidad"));
        assertEquals(59, DocumentoDte.unidadDeMedida(" Unidades "));
        assertEquals(59, DocumentoDte.unidadDeMedida(null));
        assertEquals(59, DocumentoDte.unidadDeMedida(" "));
        assertEquals(58, DocumentoDte.unidadDeMedida("Docena"));
        assertEquals(36, DocumentoDte.unidadDeMedida("libra"));
        assertEquals(99, DocumentoDte.unidadDeMedida("bandeja"));
    }

    private Venta completar(RegistroVentaRequest request, Long numero) {
        Venta.VentaBuilder builder = Venta.builder();
        DocumentoDte.completar(builder, request, principal, caja, secuencia -> numero);
        return builder.build();
    }
}
