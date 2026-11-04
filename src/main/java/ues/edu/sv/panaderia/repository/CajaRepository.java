package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Caja;

import java.util.List;
import java.util.Optional;

public interface CajaRepository extends JpaRepository<Caja, Integer> {

    List<Caja> findBySucursalIdAndActivoTrueOrderByIdAsc(Integer sucursalId);

    Optional<Caja> findFirstBySucursalIdAndActivoTrueOrderByIdAsc(Integer sucursalId);

    Optional<Caja> findByIdAndSucursalId(Integer id, Integer sucursalId);

    List<Caja> findBySucursalIdOrderByIdAsc(Integer sucursalId);

    long countBySucursalIdAndActivoTrue(Integer sucursalId);

    Optional<Caja> findFirstBySucursalIdAndNombreIgnoreCase(Integer sucursalId, String nombre);

    boolean existsBySucursalIdAndCodigo(Integer sucursalId, String codigo);
}
