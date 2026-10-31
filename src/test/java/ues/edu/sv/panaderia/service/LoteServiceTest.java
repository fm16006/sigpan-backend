package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.modelo.entity.LoteMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.repository.LoteMateriaPrimaRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoteServiceTest {

    @Mock
    private LoteMateriaPrimaRepository loteRepository;

    private final MateriaPrima harina = MateriaPrima.builder().id(5).nombre("Harina").build();

    @Test
    @DisplayName("HU-67: la salida toma primero el lote que vence antes y sigue con el siguiente")
    void primeroEnVencer() {
        LoteMateriaPrima pronto = lote("A", "2026-11-01", "3");
        LoteMateriaPrima despues = lote("B", "2026-12-01", "10");
        when(loteRepository.disponiblesParaSalida(5)).thenReturn(List.of(pronto, despues));

        String usados = new LoteService(loteRepository).salida(harina, new BigDecimal("5"));

        assertEquals(0, pronto.getCantidad().signum());
        assertEquals(0, new BigDecimal("8").compareTo(despues.getCantidad()));
        assertEquals("lote A (vence 2026-11-01) x 3; lote B (vence 2026-12-01) x 2", usados);
    }

    @Test
    @DisplayName("Lo que no alcanza en lotes sale como sin lote")
    void sinLote() {
        when(loteRepository.disponiblesParaSalida(5)).thenReturn(List.of(lote("A", null, "1")));

        String usados = new LoteService(loteRepository).salida(harina, new BigDecimal("1.5"));

        assertEquals("lote A x 1; sin lote x 0.5", usados);
    }

    private LoteMateriaPrima lote(String numero, String vence, String cantidad) {
        return LoteMateriaPrima.builder()
                .numero(numero)
                .fechaVencimiento(vence == null ? null : LocalDate.parse(vence))
                .cantidadInicial(new BigDecimal(cantidad))
                .cantidad(new BigDecimal(cantidad))
                .build();
    }
}
