package ues.edu.sv.panaderia.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ues.edu.sv.panaderia.modelo.entity.Combo;

import java.util.List;

public interface ComboRepository extends JpaRepository<Combo, Integer> {

    List<Combo> findByActivoTrue();

    /** Por categoria: [categoriaId, total de combos, combos activos]. Los combos sin categoria no aparecen. */
    @Query("select c.categoria.id, count(c), sum(case when c.activo = true then 1 else 0 end) "
            + "from Combo c where c.categoria is not null group by c.categoria.id")
    List<Object[]> contarPorCategoria();
}
