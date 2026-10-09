package ues.edu.sv.panaderia.modelo.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromocionRequest {

    private String nombre;

    private String descripcion;

    private String tipoDescuento;

    private BigDecimal valorDescuento;

    private LocalDate fechaInicio;

    private LocalDate fechaFin;
}

