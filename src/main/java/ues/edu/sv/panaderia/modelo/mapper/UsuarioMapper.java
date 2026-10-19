package ues.edu.sv.panaderia.modelo.mapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioCreateRequest;
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioUpdateRequest;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Usuario;

@Component
@RequiredArgsConstructor
public class UsuarioMapper {

    private final PasswordEncoder passwordEncoder;

    public Usuario toEntity(UsuarioCreateRequest request, Rol rol) {

        return toEntity(request, rol, null);
    }

    public Usuario toEntity(UsuarioCreateRequest request, Rol rol, Sucursal sucursal) {

        return Usuario.builder()
                .nombre(request.getNombre())
                .email(request.getEmail())
                // Nunca se guarda la contrasena en claro
                .password(passwordEncoder.encode(request.getPassword()))
                .telefono(request.getTelefono())
                .rol(rol)
                .sucursal(sucursal)
                .activo(true)
                .build();
    }

    public void updateEntity(
            Usuario usuario,
            UsuarioUpdateRequest request,
            Rol rol
    ) {

        updateEntity(usuario, request, rol, usuario.getSucursal());
    }

    public void updateEntity(
            Usuario usuario,
            UsuarioUpdateRequest request,
            Rol rol,
            Sucursal sucursal
    ) {

        usuario.setNombre(request.getNombre());
        usuario.setEmail(request.getEmail());
        usuario.setTelefono(request.getTelefono());
        usuario.setRol(rol);
        usuario.setSucursal(sucursal);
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
                .sucursalId(usuario.getSucursal() != null ? usuario.getSucursal().getId() : null)
                .sucursal(usuario.getSucursal() != null ? usuario.getSucursal().getNombre() : null)
                .build();
    }
}

