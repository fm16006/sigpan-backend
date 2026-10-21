package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;

import java.util.Optional;

public interface SucursalRepository extends JpaRepository<Sucursal, Integer> {

    /** La sucursal en la que opera la panaderia: la activa mas antigua (Principal). */
    Optional<Sucursal> findFirstByActivoTrueOrderByIdAsc();
}
