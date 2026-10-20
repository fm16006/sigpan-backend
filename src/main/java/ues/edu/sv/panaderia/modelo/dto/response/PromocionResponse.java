package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromocionResponse {

    private Integer id;

    private String nombre;

    private String descripcion;

    private String tipoDescuento;

    private BigDecimal valorDescuento;

    private LocalDate fechaInicio;

    private LocalDate fechaFin;

    private Integer prioridad;

    private Boolean activo;

    /** TODOS, CATEGORIAS o PRODUCTOS. */
    private String alcance;

    /** Categorias alcanzadas (vacio salvo con alcance CATEGORIAS). */
    @Builder.Default
    private List<Integer> categoriaIds = List.of();

    /** Nombres de las categorias alcanzadas, en el mismo orden que categoriaIds. */
    @Builder.Default
    private List<String> categorias = List.of();

    /** Productos elegidos (vacio salvo con alcance PRODUCTOS). */
    @Builder.Default
    private List<Integer> productoIds = List.of();
}
