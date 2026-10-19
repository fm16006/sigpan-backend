package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsuarioUpdateRequest {

    @NotBlank(message = "El nombre es obligatorio")
    private String nombre;

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo no es valido")
    private String email;

    private String telefono;

    @NotNull(message = "El rol es obligatorio")
    private Integer rolId;

    /** Obligatoria para el personal (cualquier rol distinto de CLIENTE). */
    private Integer sucursalId;

    @NotNull(message = "Indica si la cuenta esta activa")
    private Boolean activo;
}

