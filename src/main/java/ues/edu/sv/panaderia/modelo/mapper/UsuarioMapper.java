package ues.edu.sv.panaderia.modelo.mapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioCreateRequest;
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioUpdateRequest;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Usuario;

@Component
@RequiredArgsConstructor
public class UsuarioMapper {

    private final PasswordEncoder passwordEncoder;

    public Usuario toEntity(UsuarioCreateRequest request, Rol rol) {

        return Usuario.builder()
                .nombre(request.getNombre())
                .email(request.getEmail())
                // Nunca se guarda la contrasena en claro
                .password(passwordEncoder.encode(request.getPassword()))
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

