package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ues.edu.sv.panaderia.modelo.dto.FormatosFiscales;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmpresaRequest {

    @NotBlank(message = "La razón social es obligatoria")
    @Size(max = 120, message = "La razón social admite hasta 120 caracteres")
    private String razonSocial;

    @NotBlank(message = "El nombre comercial es obligatorio")
    @Size(max = 100, message = "El nombre comercial admite hasta 100 caracteres")
    private String nombreComercial;

    @NotBlank(message = "El NIT es obligatorio")
    @Pattern(regexp = FormatosFiscales.NIT_REGEX,
            message = "El NIT debe tener el formato 0000-000000-000-0 (o 00000000-0 si es persona natural)")
    private String nit;

    @NotBlank(message = "El NRC es obligatorio")
    @Pattern(regexp = FormatosFiscales.NRC_REGEX,
            message = "El NRC debe tener el formato nnnnnn-n (hasta 7 dígitos, guion y dígito verificador)")
    private String nrc;

    @NotBlank(message = "El giro o actividad económica es obligatorio")
    @Size(max = 150, message = "El giro admite hasta 150 caracteres")
    private String giro;

    @NotBlank(message = "La dirección es obligatoria")
    @Size(max = 200, message = "La dirección admite hasta 200 caracteres")
    private String direccion;

    @NotBlank(message = "El teléfono es obligatorio")
    @Pattern(regexp = FormatosFiscales.TELEFONO_REGEX,
            message = "El teléfono admite solo dígitos, espacios, guiones, paréntesis y +, de 8 a 20 caracteres")
    private String telefono;

    @Email(message = "El correo no tiene un formato válido")
    @Size(max = 100, message = "El correo admite hasta 100 caracteres")
    private String correo;

    /** Opcional: si falta se conserva la configuracion actual. */
    private Boolean aplicaIva;

    /** Opcional: si falta se conserva la configuracion actual. */
    private Boolean ivaIncluido;

    /** Porcentaje de IVA (13 = 13 %). Opcional: si falta se conserva la actual. */
    @DecimalMin(value = "0.00", message = "La tasa de IVA no puede ser negativa")
    @DecimalMax(value = "100.00", message = "La tasa de IVA no puede pasar de 100 %")
    @Digits(integer = 3, fraction = 2, message = "La tasa de IVA admite hasta dos decimales")
    private BigDecimal tasaIva;

    /** HU-36: actividad economica del emisor (CAT-019). Opcional: si falta se conserva; vacia se borra. */
    @Pattern(regexp = "^(\\d{2,6})?$", message = "La actividad económica es un código de 2 a 6 dígitos")
    private String codActividad;

    /** Departamento (CAT-012). Opcional como el anterior. */
    @Pattern(regexp = "^(\\d{2})?$", message = "El departamento es un código de 2 dígitos")
    private String departamento;

    /** Municipio (CAT-013). Opcional como el anterior. */
    @Pattern(regexp = "^(\\d{2})?$", message = "El municipio es un código de 2 dígitos")
    private String municipio;

    /** Tipo de establecimiento (CAT-009). Opcional como el anterior. */
    @Pattern(regexp = "^(\\d{2})?$", message = "El tipo de establecimiento es un código de 2 dígitos")
    private String tipoEstablecimiento;
}
