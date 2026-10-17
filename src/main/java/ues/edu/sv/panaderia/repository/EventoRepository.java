
package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ues.edu.sv.panaderia.modelo.entity.Evento;

import java.util.List;
import java.util.Optional;

@Repository
public interface EventoRepository extends JpaRepository<Evento, Integer> {

    Optional<Evento> findByTitulo(String titulo);

    Optional<Evento> findFirstByTituloOrderByIdAsc(String titulo);

}
