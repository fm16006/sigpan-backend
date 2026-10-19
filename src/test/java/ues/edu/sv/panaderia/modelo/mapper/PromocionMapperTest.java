package ues.edu.sv.panaderia.modelo.mapper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.modelo.dto.request.PromocionRequest;
import ues.edu.sv.panaderia.modelo.entity.Promocion;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PromocionMapperTest {

    private final PromocionMapper mapper = new PromocionMapper();

    private PromocionRequest solicitud(String mes, LocalDate inicio, LocalDate fin) {
        return PromocionRequest.builder()
                .nombre("Temporada")
                .tipoDescuento("PORCENTAJE")
                .valorDescuento(new BigDecimal("15"))
                .mes(mes)
                .fechaInicio(inicio)
                .fechaFin(fin)
                .build();
    }

    @Test
    @DisplayName("mes completo fija primer y ultimo dia y descarta las fechas del request")
    void mesCompletoFijaPrimerYUltimoDia() {
        Promocion promo = mapper.toEntity(solicitud("2026-10", LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 9)));

        assertEquals(LocalDate.of(2026, 10, 1), promo.getFechaInicio());
        assertEquals(LocalDate.of(2026, 10, 31), promo.getFechaFin());
    }

    @Test
    @DisplayName("mes de febrero bisiesto termina el 29")
    void febreroBisiesto() {
        Promocion promo = mapper.toEntity(solicitud("2028-02", null, null));

        assertEquals(LocalDate.of(2028, 2, 1), promo.getFechaInicio());
        assertEquals(LocalDate.of(2028, 2, 29), promo.getFechaFin());
    }

    @Test
    @DisplayName("sin mes se usan las fechas del rango y la prioridad por defecto es 0")
    void sinMesUsaRango() {
        Promocion promo = mapper.toEntity(solicitud(null, LocalDate.of(2026, 10, 10), LocalDate.of(2026, 10, 20)));

        assertEquals(LocalDate.of(2026, 10, 10), promo.getFechaInicio());
        assertEquals(LocalDate.of(2026, 10, 20), promo.getFechaFin());
        assertEquals(0, promo.getPrioridad());
    }
}
