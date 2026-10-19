package ues.edu.sv.panaderia.modelo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import ues.edu.sv.panaderia.modelo.dto.FormatosFiscales;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormatosFiscalesTest {

    @ParameterizedTest
    @ValueSource(strings = {"0614-010190-101-3", "0000-000000-000-0", "01234567-8"})
    @DisplayName("NIT valido: 14 digitos con guiones o NIT de persona natural (DUI)")
    void nitValido(String nit) {
        assertTrue(FormatosFiscales.nitValido(nit));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"06140101901013", "0614-010190-101", "0614-010190-1013", "614-010190-101-3",
            "0614-010190-101-33", "0614-01019A-101-3", " 0614-010190-101-3", "0614-010190-101-3 ",
            "0123456-78", "012345678", "01234567-89", "0614-010190-101-3\n"})
    @DisplayName("NIT invalido: sin guiones, con letras, espacios o largo incorrecto")
    void nitInvalido(String nit) {
        assertFalse(FormatosFiscales.nitValido(nit));
    }

    @ParameterizedTest
    @ValueSource(strings = {"123456-7", "000000-0", "1-9", "1234567-0"})
    @DisplayName("NRC valido: de 1 a 7 digitos, guion y digito verificador")
    void nrcValido(String nrc) {
        assertTrue(FormatosFiscales.nrcValido(nrc));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"1234567", "12345678-0", "123456-78", "-1", "123456-", "12A456-7", "123456 7",
            " 123456-7", "123456-7\n"})
    @DisplayName("NRC invalido: sin guion, mas de 7 digitos, verificador faltante o con letras")
    void nrcInvalido(String nrc) {
        assertFalse(FormatosFiscales.nrcValido(nrc));
    }
}
