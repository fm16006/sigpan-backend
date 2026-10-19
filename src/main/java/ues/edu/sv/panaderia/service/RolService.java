package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.config.Roles;

import ues.edu.sv.panaderia.excepcion.ConflictoException;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;


import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.dto.request.RolRequest;
import ues.edu.sv.panaderia.modelo.dto.response.RolResponse;
import ues.edu.sv.panaderia.modelo.mapper.RolMapper;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.repository.RolRepository;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class RolService {

    private final RolRepository rolRepository;
    private final RolMapper rolMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;


    // =========================
    // CREAR
    // =========================

    @Transactional
    public RolResponse crear(RolRequest request) throws JsonProcessingException {
        Rol rol = rolMapper.toEntity(request);

        rol = rolRepository.save(rol);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(),"rol creado",objectMapper.writeValueAsString(rolMapper.toResponse(rol)));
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
                .orElseThrow(() -> new RecursoNoEncontradoException("El rol no existe"));

        return rolMapper.toResponse(rol);
    }


    // =========================
    // ACTUALIZAR
    // =========================

    @Transactional
    public RolResponse actualizar(
            Integer id,
            RolRequest request
    ) throws JsonProcessingException {

        Rol rol = rolRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El rol no existe"));
        validarNoEsBase(rol);

        String nombreAnterior = rol.getNombre();

        rolMapper.updateEntity(rol, request);

        rol = rolRepository.save(rol);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),"rol actualizado",objectMapper.writeValueAsString(rolMapper.toResponse(rol)));
        if (!Objects.equals(nombreAnterior, rol.getNombre())) {
            logService.registrarCambio(TipoEvento.CAMBIO_PERMISOS.name(), "Se cambio la definicion del rol " + nombreAnterior,
                    nombreAnterior, rol.getNombre());
        }
        return rolMapper.toResponse(rol);
    }


    // =========================
    // ELIMINAR
    // =========================

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        Rol rol = rolRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El rol no existe"));
        validarNoEsBase(rol);
        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(),"rol eliminado",objectMapper.writeValueAsString(rolMapper.toResponse(rol)));
        rolRepository.delete(rol);
    }

    private void validarNoEsBase(Rol rol) {

        if (Roles.BASE.contains(rol.getNombre())) {
            throw new ConflictoException("El rol " + rol.getNombre() + " es del sistema y no se puede modificar ni eliminar");
        }
    }
}
