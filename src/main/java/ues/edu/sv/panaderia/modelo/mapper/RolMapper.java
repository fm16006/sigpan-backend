package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.RolRequest;
import ues.edu.sv.panaderia.modelo.dto.response.RolResponse;
import ues.edu.sv.panaderia.modelo.entity.Rol;

@Component
public class RolMapper {

    public Rol toEntity(RolRequest request) {

        return Rol.builder()
                .nombre(request.getNombre())
                .build();
    }

    public void updateEntity(Rol rol, RolRequest request) {

        rol.setNombre(request.getNombre());
    }

    public RolResponse toResponse(Rol rol) {

        return RolResponse.builder()
                .id(rol.getId())
                .nombre(rol.getNombre())
                .build();
    }
}

