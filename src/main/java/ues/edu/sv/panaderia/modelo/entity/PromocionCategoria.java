package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

/** Categoria alcanzada por una promocion de alcance CATEGORIAS. */
@Entity
@Table(name = "promocion_categoria")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromocionCategoria {

    @EmbeddedId
    private Clave id;

    public static PromocionCategoria de(Integer promocionId, Integer categoriaId) {
        return new PromocionCategoria(new Clave(promocionId, categoriaId));
    }

    public Integer promocionId() {
        return id.getPromocionId();
    }

    public Integer categoriaId() {
        return id.getCategoriaId();
    }

    @Embeddable
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Clave implements Serializable {

        @Column(name = "promocion_id", nullable = false)
        private Integer promocionId;

        @Column(name = "categoria_id", nullable = false)
        private Integer categoriaId;
    }
}
