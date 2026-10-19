package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ues.edu.sv.panaderia.modelo.entity.Proveedor;

import java.time.LocalDate;
import java.util.List;

public interface ProveedorRepository extends JpaRepository<Proveedor, Integer> {

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Integer id);

    boolean existsByNit(String nit);

    boolean existsByNitAndIdNot(String nit, Integer id);

    interface ResumenCompras {
        Integer getProveedorId();

        Long getCompras();

        LocalDate getUltimaCompra();
    }

    @Query("""
            SELECT c.proveedor.id AS proveedorId, COUNT(c) AS compras, MAX(c.fecha) AS ultimaCompra
            FROM Compra c
            GROUP BY c.proveedor.id
            """)
    List<ResumenCompras> resumenDeCompras();
}
