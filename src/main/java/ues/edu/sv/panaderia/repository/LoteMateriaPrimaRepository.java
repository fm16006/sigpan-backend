package ues.edu.sv.panaderia.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ues.edu.sv.panaderia.modelo.entity.LoteMateriaPrima;

import java.time.LocalDate;
import java.util.List;

public interface LoteMateriaPrimaRepository extends JpaRepository<LoteMateriaPrima, Integer> {

    /** HU-67: lotes con existencia, primero el que vence antes; los sin vencimiento al final, por antiguedad. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select l from LoteMateriaPrima l
            where l.materiaPrima.id = :materiaPrimaId and l.cantidad > 0
            order by case when l.fechaVencimiento is null then 1 else 0 end,
                     l.fechaVencimiento, l.fechaIngreso, l.id""")
    List<LoteMateriaPrima> disponiblesParaSalida(@Param("materiaPrimaId") Integer materiaPrimaId);

    @Query("""
            select l from LoteMateriaPrima l
            where l.materiaPrima.id = :materiaPrimaId and l.cantidad > 0
            order by case when l.fechaVencimiento is null then 1 else 0 end,
                     l.fechaVencimiento, l.fechaIngreso, l.id""")
    List<LoteMateriaPrima> conExistencia(@Param("materiaPrimaId") Integer materiaPrimaId);

    @Query("""
            select l from LoteMateriaPrima l join fetch l.materiaPrima m
            where l.cantidad > 0 and l.fechaVencimiento is not null and l.fechaVencimiento <= :hasta
              and m.activo = true
            order by l.fechaVencimiento, m.nombre""")
    List<LoteMateriaPrima> porVencer(@Param("hasta") LocalDate hasta);
}
