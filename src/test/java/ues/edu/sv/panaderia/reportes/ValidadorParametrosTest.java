package ues.edu.sv.panaderia.reportes;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.excepcion.ParametrosInvalidosException;
import ues.edu.sv.panaderia.reportes.modelo.CategoriaReporte;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.OpcionParametro;
import ues.edu.sv.panaderia.reportes.modelo.ParametroReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametrosReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidadorParametrosTest {

    private ValidadorParametros validador;
    private DefinicionReporte definicion;

    @BeforeEach
    void preparar() {
        ReportesProperties propiedades = new ReportesProperties();
        propiedades.setDiasMaximosRango(366);
        validador = new ValidadorParametros(propiedades);
        definicion = new DefinicionReporte("RG-98", "Prueba", "prueba", CategoriaReporte.GENERAL, "Decisión",
                List.of(
                        ParametroReporte.rangoFechas("desde", "hasta", "Período", "2026-10-01", "2026-10-19"),
                        ParametroReporte.lista("modo", "Modo", true, "A",
                                List.of(new OpcionParametro("A", "Uno"), new OpcionParametro("B", "Dos"))),
                        ParametroReporte.entero("tope", "Tope", false, null, 1, 10),
                        ParametroReporte.booleano("detalle", "Con detalle", null),
                        ParametroReporte.fecha("corte", "Fecha de corte", false, null)),
                List.of(ColumnaReporte.de("a", "A", TipoColumna.TEXTO)),
                List.of(Roles.ADMINISTRADOR), false, null);
    }

    private Map<String, String> errores(Map<String, String> crudos) {
        return assertThrows(ParametrosInvalidosException.class, () -> validador.validar(definicion, crudos))
                .getErrores();
    }

    @Test
    @DisplayName("aplica los valores por defecto cuando el parámetro no llega")
    void valoresPorDefecto() {
        ParametrosReporte p = validador.validar(definicion, Map.of());
        assertEquals(LocalDate.of(2026, 10, 1), p.fechaObligatoria("desde"));
        assertEquals(LocalDate.of(2026, 10, 19), p.fechaObligatoria("hasta"));
        assertEquals("A", p.texto("modo").orElseThrow());
        assertFalse(p.booleano("detalle"));
        assertTrue(p.entero("tope").isEmpty());
    }

    @Test
    @DisplayName("tipa fechas, enteros, listas y booleanos")
    void tipado() {
        ParametrosReporte p = validador.validar(definicion, Map.of(
                "desde", "2026-01-01", "hasta", "2026-12-31", "modo", "B", "tope", "5", "detalle", "true",
                "corte", "2026-03-15"));
        assertEquals(LocalDate.of(2026, 12, 31), p.fechaObligatoria("hasta"));
        assertEquals("B", p.texto("modo").orElseThrow());
        assertEquals(5, p.entero("tope").orElseThrow());
        assertTrue(p.booleano("detalle"));
        assertEquals(LocalDate.of(2026, 3, 15), p.fecha("corte").orElseThrow());
    }

    @Test
    @DisplayName("el rango exige desde <= hasta, con mensaje en el campo 'hasta'")
    void rangoInvertido() {
        Map<String, String> errores = errores(Map.of("desde", "2026-10-19", "hasta", "2026-10-01"));
        assertEquals("La fecha final no puede ser anterior a la inicial.", errores.get("hasta"));
    }

    @Test
    @DisplayName("el rango no puede superar el máximo configurado (366 días)")
    void rangoMaximo() {
        assertEquals(366, validador.validar(definicion,
                Map.of("desde", "2026-01-01", "hasta", "2027-01-01")).fechaObligatoria("hasta")
                .toEpochDay() - LocalDate.of(2026, 1, 1).toEpochDay() + 1);

        Map<String, String> errores = errores(Map.of("desde", "2026-01-01", "hasta", "2027-01-02"));
        assertTrue(errores.get("hasta").contains("366"), errores.toString());
    }

    @Test
    @DisplayName("el máximo del rango es configurable")
    void rangoMaximoConfigurable() {
        ReportesProperties corto = new ReportesProperties();
        corto.setDiasMaximosRango(31);
        ValidadorParametros estricto = new ValidadorParametros(corto);
        assertThrows(ParametrosInvalidosException.class, () -> estricto.validar(definicion,
                Map.of("desde", "2026-01-01", "hasta", "2026-02-15")));
    }

    @Test
    @DisplayName("un mensaje en español por cada campo inválido")
    void unMensajePorCampo() {
        Map<String, String> errores = errores(Map.of(
                "desde", "ayer", "hasta", "2026-13-40", "modo", "Z", "tope", "99", "detalle", "quizá",
                "corte", "15/03/2026", "otro", "1"));
        assertTrue(errores.get("desde").contains("fecha válida"), errores.toString());
        assertTrue(errores.get("hasta").contains("fecha válida"), errores.toString());
        assertTrue(errores.get("modo").contains("no es válida"), errores.toString());
        assertTrue(errores.get("tope").contains("mayor que 10"), errores.toString());
        assertTrue(errores.get("detalle").contains("verdadero o falso"), errores.toString());
        assertTrue(errores.get("corte").contains("AAAA-MM-DD"), errores.toString());
        assertEquals("Parámetro no reconocido.", errores.get("otro"));
    }

    @Test
    @DisplayName("un entero no numérico o por debajo del mínimo se rechaza")
    void enteros() {
        assertTrue(errores(Map.of("tope", "abc")).get("tope").contains("número entero"));
        assertTrue(errores(Map.of("tope", "0")).get("tope").contains("menor que 1"));
    }

    @Test
    @DisplayName("el rango obligatorio exige ambas fechas")
    void rangoIncompleto() {
        DefinicionReporte sinDefecto = new DefinicionReporte("RG-97", "Prueba", "prueba",
                CategoriaReporte.GENERAL, "Decisión",
                List.of(ParametroReporte.rangoFechas("desde", "hasta", "Período", null, null)),
                List.of(ColumnaReporte.de("a", "A", TipoColumna.TEXTO)), List.of(Roles.ADMINISTRADOR), false, null);

        Map<String, String> vacio = assertThrows(ParametrosInvalidosException.class,
                () -> validador.validar(sinDefecto, Map.of())).getErrores();
        assertEquals("Indicá la fecha inicial.", vacio.get("desde"));
        assertEquals("Indicá la fecha final.", vacio.get("hasta"));

        Map<String, String> medio = assertThrows(ParametrosInvalidosException.class,
                () -> validador.validar(sinDefecto, Map.of("desde", "2026-10-01"))).getErrores();
        assertEquals("Indicá la fecha final.", medio.get("hasta"));
    }
}
