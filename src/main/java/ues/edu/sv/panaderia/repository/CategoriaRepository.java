package ues.edu.sv.panaderia.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Categoria;

public interface CategoriaRepository extends JpaRepository<Categoria, Integer> {
}