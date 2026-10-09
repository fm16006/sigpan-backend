package ues.edu.sv.panaderia.modelo.mapper;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioCreateRequest;
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioUpdateRequest;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Usuario;

@Component
public class UsuarioMapper {

    public Usuario toEntity(UsuarioCreateRequest request, Rol rol) {

        return Usuario.builder()
                .nombre(request.getNombre())
                .email(request.getEmail())
                .password(request.getPassword())
                .telefono(request.getTelefono())
                .rol(rol)
                .activo(true)
                .build();
    }

    public void updateEntity(
            Usuario usuario,
            UsuarioUpdateRequest request,
            Rol rol
    ) {

        usuario.setNombre(request.getNombre());
        usuario.setEmail(request.getEmail());
        usuario.setTelefono(request.getTelefono());
        usuario.setRol(rol);
        usuario.setActivo(request.getActivo());
    }

    public UsuarioResponse toResponse(Usuario usuario) {

        return UsuarioResponse.builder()
                .id(usuario.getId())
                .nombre(usuario.getNombre())
                .email(usuario.getEmail())
                .telefono(usuario.getTelefono())
                .rolId(usuario.getRol().getId())
                .rol(usuario.getRol().getNombre())
                .activo(usuario.getActivo())
                .build();
    }
}

