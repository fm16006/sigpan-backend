package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;

import java.util.List;
import java.util.Optional;

public interface SucursalRepository extends JpaRepository<Sucursal, Integer> {

    List<Sucursal> findAllByOrderByNombreAsc();

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Integer id);

    long countByActivoTrue();

    /** Sucursal que atiende los pedidos en linea: la activa mas antigua. */
    Optional<Sucursal> findFirstByActivoTrueOrderByIdAsc();
}
