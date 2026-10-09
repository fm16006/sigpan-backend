package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.ProduccionDetalle;

import java.util.List;

public interface ProduccionDetalleRepository
        extends JpaRepository<ProduccionDetalle, Integer> {

    List<ProduccionDetalle> findByProduccionId(
            Integer produccionId
    );

    List<ProduccionDetalle> findByMateriaPrimaId(
            Integer materiaPrimaId
    );
}
