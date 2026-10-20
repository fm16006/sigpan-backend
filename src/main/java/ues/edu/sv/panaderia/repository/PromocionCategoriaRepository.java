package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.PromocionCategoria;

import java.util.Collection;
import java.util.List;

public interface PromocionCategoriaRepository extends JpaRepository<PromocionCategoria, PromocionCategoria.Clave> {

    List<PromocionCategoria> findByIdPromocionId(Integer promocionId);

    List<PromocionCategoria> findByIdPromocionIdIn(Collection<Integer> promocionIds);
}
