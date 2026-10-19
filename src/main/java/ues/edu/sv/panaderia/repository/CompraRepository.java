package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ues.edu.sv.panaderia.modelo.entity.Compra;

public interface CompraRepository extends JpaRepository<Compra, Integer>, JpaSpecificationExecutor<Compra> {

    boolean existsByProveedorIdAndNumeroDocumento(Integer proveedorId, String numeroDocumento);

    boolean existsByProveedorId(Integer proveedorId);
}
