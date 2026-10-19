package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

/** Combo activo que se puede vender en el punto de venta, con cuantos alcanzan en la sucursal. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComboPosResponse {

    private Integer id;

    private String nombre;

    private String descripcion;

    private BigDecimal precio;

    /** Null si el combo no tiene categoria: el punto de venta lo agrupa en "Combos". */
    private Integer categoriaId;

    private String categoria;

    private Integer sucursalId;

    /** Cuantos combos completos alcanzan con la existencia de la sucursal. */
    private Integer disponible;

    private List<ComboPosLineaResponse> lineas;
}
