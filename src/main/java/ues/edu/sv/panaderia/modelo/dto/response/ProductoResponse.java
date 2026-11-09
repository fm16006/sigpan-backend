package ues.edu.sv.panaderia.modelo.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.config.TipoProducto;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductoResponse {

    private Integer id;

    private String codigo;

    private String nombre;

    private String descripcion;

    private BigDecimal precio;

    private Integer categoriaId;

    private String categoria;

    private Boolean activo;

    private String imagenUrl;

    /** Interruptor manual del punto de venta. */
    private Boolean disponiblePos;

    /** Interruptor manual de la tienda en linea. */
    private Boolean disponibleTienda;

    /** Existencia del producto. */
    private Integer disponible;

    private Integer stockMinimo;

    private Boolean agotado;

    private String unidadVenta;

    private String alergenos;

    private Especialidad especialidad;

    private TipoProducto tipo;

    /** Exento de IVA: nunca se grava aunque la empresa aplique IVA. */
    private Boolean exentoIva;
    private Integer anticipacionHoras;

    /**
     * Solo REVENTA: costo promedio ponderado de sus compras. Es informacion de negocio: solo la ven los roles de
     * {@code Roles.CON_COSTOS}; para el resto (el catalogo es publico) es null y el campo no sale en el JSON.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal costoPromedio;
}
