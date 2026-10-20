package ues.edu.sv.panaderia.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.PromocionProducto;

import java.util.Collection;
import java.util.List;

public interface PromocionProductoRepository extends JpaRepository<PromocionProducto, Integer> {

    List<PromocionProducto> findByProductoId(Integer productoId);

    List<PromocionProducto> findByPromocionId(Integer promocionId);

    List<PromocionProducto> findByPromocionIdIn(Collection<Integer> promocionIds);

    List<PromocionProducto> findByPromocionActivoTrue();

    boolean existsByPromocionIdAndProductoIdAndIdNot(Integer promocionId, Integer productoId, Integer id);

}
