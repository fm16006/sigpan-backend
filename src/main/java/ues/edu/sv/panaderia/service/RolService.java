package ues.edu.sv.panaderia.service;


import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.request.RolRequest;
import ues.edu.sv.panaderia.modelo.dto.response.RolResponse;
import ues.edu.sv.panaderia.modelo.mapper.RolMapper;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.repository.RolRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RolService {

    private final RolRepository rolRepository;
    private final RolMapper rolMapper;


    // =========================
    // CREAR
    // =========================

    @Transactional
    public RolResponse crear(RolRequest request) {

        Rol rol = rolMapper.toEntity(request);

        rol = rolRepository.save(rol);

        return rolMapper.toResponse(rol);
    }


    // =========================
    // LISTAR
    // =========================

    @Transactional(readOnly = true)
    public List<RolResponse> listar() {

        return rolRepository.findAll()
                .stream()
                .map(rolMapper::toResponse)
                .toList();
    }


    // =========================
    // BUSCAR POR ID
    // =========================

    @Transactional(readOnly = true)
    public RolResponse buscarPorId(Integer id) {

        Rol rol = rolRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "El rol no existe"
                ));

        return rolMapper.toResponse(rol);
    }


    // =========================
    // ACTUALIZAR
    // =========================

    @Transactional
    public RolResponse actualizar(
            Integer id,
            RolRequest request
    ) {

        Rol rol = rolRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "El rol no existe"
                ));

        rolMapper.updateEntity(rol, request);

        rol = rolRepository.save(rol);

        return rolMapper.toResponse(rol);
    }


    // =========================
    // ELIMINAR
    // =========================

    @Transactional
    public void eliminar(Integer id) {

        Rol rol = rolRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "El rol no existe"
                ));

        rolRepository.delete(rol);
    }
}

