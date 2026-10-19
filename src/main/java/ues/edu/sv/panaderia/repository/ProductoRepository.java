package ues.edu.sv.panaderia.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ues.edu.sv.panaderia.modelo.entity.Producto;

import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Integer> {

    List<Producto> findByCategoriaId(Integer categoriaId);

    List<Producto> findByActivoTrue();

    boolean existsByCodigo(String codigo);

    boolean existsByCodigoAndIdNot(String codigo, Integer id);

    /** Por categoria: [categoriaId, total de productos, productos activos]. */
    @Query("select p.categoria.id, count(p), sum(case when p.activo = true then 1 else 0 end) "
            + "from Producto p group by p.categoria.id")
    List<Object[]> contarPorCategoria();
}
