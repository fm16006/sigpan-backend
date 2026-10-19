package ues.edu.sv.panaderia.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ues.edu.sv.panaderia.modelo.entity.Empresa;

public interface EmpresaRepository extends JpaRepository<Empresa, Integer> {
}
