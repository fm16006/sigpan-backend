package ues.edu.sv.panaderia.modelo.dto.response;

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

    /** Existencia en la sucursal consultada (la tienda en linea por defecto) o la suma de todas. */
    private Integer disponible;

    /** Sucursal a la que corresponde `disponible`; null cuando es la suma de todas. */
    private Integer sucursalId;

    private Integer stockMinimo;

    private Boolean agotado;

    private String unidadVenta;

    private String alergenos;

    private Especialidad especialidad;

    private TipoProducto tipo;

    /** Exento de IVA: nunca se grava aunque la empresa aplique IVA. */
    private Boolean exentoIva;

    /** Solo REVENTA: costo promedio ponderado de sus compras. Null para los elaborados. */
    private BigDecimal costoPromedio;
}
