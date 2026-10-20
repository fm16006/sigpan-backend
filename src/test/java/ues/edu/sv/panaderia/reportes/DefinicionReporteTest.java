package ues.edu.sv.panaderia.reportes;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.reportes.modelo.CategoriaReporte;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefinicionReporteTest {

    private static DefinicionReporte con(List<String> roles, boolean exponeCostos) {
        return new DefinicionReporte("RS-03", "Rentabilidad", "rentabilidad", CategoriaReporte.SUMARIZADO, "x",
                List.of(), List.of(ColumnaReporte.de("a", "A", TipoColumna.TEXTO)), roles, exponeCostos, null);
    }

    @Test
    @DisplayName("HU-03: un reporte con costos o márgenes no puede abrirse al CAJERO")
    void cajeroNuncaVeCostos() {
        assertThrows(IllegalArgumentException.class,
                () -> con(List.of(Roles.ADMINISTRADOR, Roles.CAJERO), true));
    }

    @Test
    @DisplayName("permiteA solo acepta los roles del contrato")
    void permiteA() {
        DefinicionReporte definicion = con(List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION), true);
        assertTrue(definicion.permiteA(Roles.ADMINISTRADOR));
        assertFalse(definicion.permiteA(Roles.CAJERO));
        assertFalse(definicion.permiteA(Roles.CLIENTE));
        assertFalse(definicion.permiteA(null));
    }
}
