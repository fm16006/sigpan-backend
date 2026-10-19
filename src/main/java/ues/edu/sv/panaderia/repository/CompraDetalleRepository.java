package ues.edu.sv.panaderia.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.CompraDetalle;

import java.util.List;

public interface CompraDetalleRepository extends JpaRepository<CompraDetalle, Integer> {

    @Query("""
            SELECT d FROM CompraDetalle d
            JOIN FETCH d.compra c
            JOIN FETCH c.proveedor
            WHERE d.materiaPrima.id = :materiaPrimaId
            ORDER BY c.fecha DESC, c.id DESC, d.id DESC
            """)
    List<CompraDetalle> ultimasDeMateriaPrima(@Param("materiaPrimaId") Integer materiaPrimaId, Pageable pageable);

    @Query("""
            SELECT d FROM CompraDetalle d
            JOIN FETCH d.compra c
            JOIN FETCH c.proveedor
            WHERE d.producto.id = :productoId
            ORDER BY c.fecha DESC, c.id DESC, d.id DESC
            """)
    List<CompraDetalle> ultimasDeProducto(@Param("productoId") Integer productoId, Pageable pageable);
}
