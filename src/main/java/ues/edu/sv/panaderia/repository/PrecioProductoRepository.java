package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.PrecioProducto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PrecioProductoRepository extends JpaRepository<PrecioProducto, Integer> {

    List<PrecioProducto> findByProductoIdOrderByVigenteDesdeDesc(Integer productoId);

    Optional<PrecioProducto> findFirstByProductoIdAndVigenteHastaIsNull(Integer productoId);

    /** Precio que regia en un momento dado. */
    @Query("""
            select p from PrecioProducto p
            where p.producto.id = :productoId and p.vigenteDesde <= :momento
              and (p.vigenteHasta is null or p.vigenteHasta > :momento)""")
    Optional<PrecioProducto> vigenteEn(@Param("productoId") Integer productoId, @Param("momento") LocalDateTime momento);
}
