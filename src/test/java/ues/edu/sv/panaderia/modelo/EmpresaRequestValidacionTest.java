package ues.edu.sv.panaderia.modelo;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.modelo.dto.request.EmpresaRequest;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Bean Validation del request de empresa: NIT y NRC salvadorenos, campos obligatorios, correo opcional. */
class EmpresaRequestValidacionTest {

    private static ValidatorFactory fabrica;
    private static Validator validador;

    @BeforeAll
    static void iniciar() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validador = fabrica.getValidator();
    }

    @AfterAll
    static void cerrar() {
        fabrica.close();
    }

    private EmpresaRequest valido() {
        return EmpresaRequest.builder()
                .razonSocial("SigPan, S.A. de C.V.")
                .nombreComercial("Panadería SigPan")
                .nit("0614-010190-101-3")
                .nrc("123456-7")
                .giro("Elaboración y venta de pan")
                .direccion("San Salvador, El Salvador")
                .telefono("2222-3333")
                .correo("contacto@sigpan.com.sv")
                .build();
    }

    private Set<String> camposInvalidos(EmpresaRequest request) {
        return validador.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    @Test
    @DisplayName("un request completo y con formatos correctos es valido")
    void valido_pasa() {
        assertTrue(validador.validate(valido()).isEmpty());
    }

    @Test
    @DisplayName("el correo es opcional y los datos de la semilla (placeholders) pasan la validacion")
    void correoOpcionalYSemilla() {
        EmpresaRequest semilla = valido();
        semilla.setCorreo(null);
        semilla.setNit("0000-000000-000-0");
        semilla.setNrc("000000-0");
        semilla.setTelefono("0000-0000");
        assertTrue(validador.validate(semilla).isEmpty());
    }

    @Test
    @DisplayName("HU-36: los codigos DTE del emisor son opcionales, vacios se aceptan y mal formados se rechazan")
    void codigosDteDelEmisor() {
        EmpresaRequest r = valido();
        r.setCodActividad("10711");
        r.setDepartamento("06");
        r.setMunicipio("");
        r.setTipoEstablecimiento("02");
        assertTrue(validador.validate(r).isEmpty());

        r.setCodActividad("panaderia");
        r.setDepartamento("6");
        assertEquals(Set.of("codActividad", "departamento"), camposInvalidos(r));
    }

    @Test
    @DisplayName("NIT mal formado se rechaza con mensaje claro")
    void nitInvalido_rechaza() {
        EmpresaRequest r = valido();
        r.setNit("06140101901013");
        assertEquals(Set.of("nit"), camposInvalidos(r));
        assertTrue(validador.validate(r).iterator().next().getMessage().contains("0000-000000-000-0"));
    }

    @Test
    @DisplayName("NIT de persona natural (DUI) se acepta")
    void nitDui_acepta() {
        EmpresaRequest r = valido();
        r.setNit("01234567-8");
        assertTrue(validador.validate(r).isEmpty());
    }

    @Test
    @DisplayName("NRC mal formado se rechaza")
    void nrcInvalido_rechaza() {
        EmpresaRequest r = valido();
        r.setNrc("12345678-9");
        assertEquals(Set.of("nrc"), camposInvalidos(r));
    }

    @Test
    @DisplayName("campos obligatorios vacios se rechazan")
    void obligatorios() {
        EmpresaRequest r = new EmpresaRequest();
        assertEquals(Set.of("razonSocial", "nombreComercial", "nit", "nrc", "giro", "direccion", "telefono"),
                camposInvalidos(r));
    }

    @Test
    @DisplayName("correo y telefono con formato invalido se rechazan")
    void correoYTelefono() {
        EmpresaRequest r = valido();
        r.setCorreo("sin-arroba");
        r.setTelefono("abc");
        assertEquals(Set.of("correo", "telefono"), camposInvalidos(r));
    }

    @Test
    @DisplayName("la configuracion del IVA es opcional y una tasa de 0 a 100 con hasta dos decimales es valida")
    void ivaValido() {
        EmpresaRequest r = valido();
        assertTrue(validador.validate(r).isEmpty());
        for (String tasa : new String[]{"0", "13", "13.00", "16.5", "100", "100.00"}) {
            r.setTasaIva(new java.math.BigDecimal(tasa));
            r.setAplicaIva(true);
            r.setIvaIncluido(false);
            assertTrue(validador.validate(r).isEmpty(), tasa);
        }
    }

    @Test
    @DisplayName("la tasa de IVA no puede ser negativa, pasar de 100 ni tener mas de dos decimales")
    void ivaInvalido() {
        for (String tasa : new String[]{"-0.01", "100.01", "101", "13.005", "1000"}) {
            EmpresaRequest r = valido();
            r.setTasaIva(new java.math.BigDecimal(tasa));
            assertEquals(Set.of("tasaIva"), camposInvalidos(r), tasa);
        }
    }
}
