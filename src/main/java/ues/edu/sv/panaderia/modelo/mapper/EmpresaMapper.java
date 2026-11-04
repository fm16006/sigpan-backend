package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.EmpresaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.EmpresaResponse;
import ues.edu.sv.panaderia.modelo.entity.Empresa;

import java.math.RoundingMode;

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
        if (request.getAplicaIva() != null) {
            empresa.setAplicaIva(request.getAplicaIva());
        }
        if (request.getIvaIncluido() != null) {
            empresa.setIvaIncluido(request.getIvaIncluido());
        }
        if (request.getTasaIva() != null) {
            empresa.setTasaIva(request.getTasaIva().setScale(2, RoundingMode.HALF_UP));
        }
        // HU-36: datos del emisor en el DTE. Si faltan se conservan; vacios se borran.
        if (request.getCodActividad() != null) {
            empresa.setCodActividad(vacioANulo(request.getCodActividad()));
        }
        if (request.getDepartamento() != null) {
            empresa.setDepartamento(vacioANulo(request.getDepartamento()));
        }
        if (request.getMunicipio() != null) {
            empresa.setMunicipio(vacioANulo(request.getMunicipio()));
        }
        if (request.getTipoEstablecimiento() != null) {
            empresa.setTipoEstablecimiento(vacioANulo(request.getTipoEstablecimiento()));
        }
    }

    private static String vacioANulo(String valor) {
        return valor.isBlank() ? null : valor.trim();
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
                .aplicaIva(empresa.getAplicaIva())
                .ivaIncluido(empresa.getIvaIncluido())
                .tasaIva(empresa.getTasaIva())
                .codActividad(empresa.getCodActividad())
                .departamento(empresa.getDepartamento())
                .municipio(empresa.getMunicipio())
                .tipoEstablecimiento(empresa.getTipoEstablecimiento())
                .logoUrl(empresa.getLogoUrl())
                .actualizadoEn(empresa.getActualizadoEn())
                .build();
    }
}
