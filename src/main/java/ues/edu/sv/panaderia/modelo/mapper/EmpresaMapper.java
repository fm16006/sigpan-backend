package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.EmpresaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.EmpresaResponse;
import ues.edu.sv.panaderia.modelo.entity.Empresa;

@Component
public class EmpresaMapper {

    public void updateEntity(Empresa empresa, EmpresaRequest request) {
        empresa.setRazonSocial(request.getRazonSocial().trim());
        empresa.setNombreComercial(request.getNombreComercial().trim());
        empresa.setNit(request.getNit().trim());
        empresa.setNrc(request.getNrc().trim());
        empresa.setGiro(request.getGiro().trim());
        empresa.setDireccion(request.getDireccion().trim());
        empresa.setTelefono(request.getTelefono().trim());
        String correo = request.getCorreo() == null ? "" : request.getCorreo().trim();
        empresa.setCorreo(correo.isEmpty() ? null : correo);
    }

    public EmpresaResponse toResponse(Empresa empresa) {
        return EmpresaResponse.builder()
                .razonSocial(empresa.getRazonSocial())
                .nombreComercial(empresa.getNombreComercial())
                .nit(empresa.getNit())
                .nrc(empresa.getNrc())
                .giro(empresa.getGiro())
                .direccion(empresa.getDireccion())
                .telefono(empresa.getTelefono())
                .correo(empresa.getCorreo())
                .logoUrl(empresa.getLogoUrl())
                .actualizadoEn(empresa.getActualizadoEn())
                .build();
    }
}
