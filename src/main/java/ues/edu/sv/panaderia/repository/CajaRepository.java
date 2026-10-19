package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Caja;

import java.util.List;
import java.util.Optional;

public interface CajaRepository extends JpaRepository<Caja, Integer> {

    List<Caja> findBySucursalIdOrderByCodigoAsc(Integer sucursalId);

    List<Caja> findBySucursalIdAndActivoTrueOrderByIdAsc(Integer sucursalId);

    Optional<Caja> findFirstBySucursalIdAndActivoTrueOrderByIdAsc(Integer sucursalId);

    Optional<Caja> findByIdAndSucursalId(Integer id, Integer sucursalId);

    long countBySucursalIdAndActivoTrue(Integer sucursalId);

    boolean existsBySucursalIdAndCodigoIgnoreCase(Integer sucursalId, String codigo);

    boolean existsBySucursalIdAndCodigoIgnoreCaseAndIdNot(Integer sucursalId, String codigo, Integer id);

    boolean existsBySucursalIdAndNombreIgnoreCase(Integer sucursalId, String nombre);

    boolean existsBySucursalIdAndNombreIgnoreCaseAndIdNot(Integer sucursalId, String nombre, Integer id);
}
