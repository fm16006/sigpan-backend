package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductoResponse {

    private Integer id;

    private String nombre;

    private String descripcion;

    private BigDecimal precio;

    private Integer categoriaId;

    private String categoria;

    private Boolean activo;

    private String imagenUrl;

    private Integer disponible;

    private Integer stockMinimo;
}
