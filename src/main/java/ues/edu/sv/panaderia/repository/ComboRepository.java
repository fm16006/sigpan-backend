package ues.edu.sv.panaderia.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Combo;

import java.util.List;

public interface ComboRepository extends JpaRepository<Combo, Integer> {

    List<Combo> findByActivoTrue();
}