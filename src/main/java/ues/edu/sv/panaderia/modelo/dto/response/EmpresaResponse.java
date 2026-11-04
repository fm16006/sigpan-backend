package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmpresaResponse {

    private String razonSocial;
    private String nombreComercial;
    private String nit;
    private String nrc;
    private String giro;
    private String direccion;
    private String telefono;
    private String correo;
    private Boolean aplicaIva;
    private Boolean ivaIncluido;
    /** Porcentaje (13.00 = 13 %). */
    private BigDecimal tasaIva;
    /** HU-36: emisor en el DTE (CAT-019, CAT-012, CAT-013 y CAT-009). */
    private String codActividad;
    private String departamento;
    private String municipio;
    private String tipoEstablecimiento;
    private String logoUrl;
    private LocalDateTime actualizadoEn;
}
