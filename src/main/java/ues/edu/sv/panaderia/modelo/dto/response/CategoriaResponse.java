package ues.edu.sv.panaderia.modelo.dto.response;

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
public class CategoriaResponse {

    private Integer id;

    private String nombre;

    private String descripcion;

    private Boolean activo;

    /** Productos de la categoria (activos o no). */
    @Builder.Default
    private Integer productos = 0;

    /** Productos activos de la categoria. */
    @Builder.Default
    private Integer productosActivos = 0;

    /** Combos de la categoria (activos o no). */
    @Builder.Default
    private Integer combos = 0;

    /** Combos activos de la categoria. */
    @Builder.Default
    private Integer combosActivos = 0;
}
