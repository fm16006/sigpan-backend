package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioCreateRequest;
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioUpdateRequest;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.modelo.mapper.UsuarioMapper;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final UsuarioMapper usuarioMapper;


    // =========================
    // CREAR USUARIO
    // =========================

    @Transactional
    public UsuarioResponse crear(UsuarioCreateRequest request) {

        if (usuarioRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new RuntimeException("El correo ya está registrado");
        }

        Rol rol = rolRepository.findById(request.getRolId())
                .orElseThrow(() -> new RuntimeException("El rol no existe"));

        Usuario usuario = usuarioMapper.toEntity(request, rol);

        usuario = usuarioRepository.save(usuario);

        return usuarioMapper.toResponse(usuario);
    }


    // =========================
    // LISTAR USUARIOS
    // =========================

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listar() {

        return usuarioRepository.findAll()
                .stream()
                .map(usuarioMapper::toResponse)
                .toList();
    }


    // =========================
    // BUSCAR POR ID
    // =========================

    @Transactional(readOnly = true)
    public UsuarioResponse buscarPorId(Integer id) {

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "El usuario no existe"
                ));

        return usuarioMapper.toResponse(usuario);
    }


    // =========================
    // ACTUALIZAR USUARIO
    // =========================

    @Transactional
    public UsuarioResponse actualizar(
            Integer id,
            UsuarioUpdateRequest request
    ) {

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "El usuario no existe"
                ));

        Rol rol = rolRepository.findById(request.getRolId())
                .orElseThrow(() -> new RuntimeException(
                        "El rol no existe"
                ));

        usuarioMapper.updateEntity(usuario, request, rol);

        usuario = usuarioRepository.save(usuario);

        return usuarioMapper.toResponse(usuario);
    }


    // =========================
    // ELIMINAR USUARIO
    // =========================

    @Transactional
    public void eliminar(Integer id) {

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "El usuario no existe"
                ));

        usuarioRepository.delete(usuario);
    }
}

