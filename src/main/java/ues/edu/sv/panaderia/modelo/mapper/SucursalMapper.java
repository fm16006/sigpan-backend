package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.CajaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.SucursalRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.SucursalResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;

import java.util.List;

@Component
public class SucursalMapper {

    public Sucursal toEntity(SucursalRequest request) {

        return Sucursal.builder()
                .nombre(request.getNombre().trim())
                .codigo(request.getCodigo().trim().toUpperCase())
                .direccion(limpiar(request.getDireccion()))
                .telefono(limpiar(request.getTelefono()))
                .horario(limpiar(request.getHorario()))
                .activo(request.getActivo() == null || request.getActivo())
                .build();
    }

    public void updateEntity(Sucursal sucursal, SucursalRequest request) {

        sucursal.setNombre(request.getNombre().trim());
        sucursal.setCodigo(request.getCodigo().trim().toUpperCase());
        sucursal.setDireccion(limpiar(request.getDireccion()));
        sucursal.setTelefono(limpiar(request.getTelefono()));
        sucursal.setHorario(limpiar(request.getHorario()));
        if (request.getActivo() != null) {
            sucursal.setActivo(request.getActivo());
        }
    }

    public SucursalResponse toResponse(Sucursal sucursal, long cantidadUsuarios, List<Caja> cajas) {

        return SucursalResponse.builder()
                .id(sucursal.getId())
                .nombre(sucursal.getNombre())
                .codigo(sucursal.getCodigo())
                .direccion(sucursal.getDireccion())
                .telefono(sucursal.getTelefono())
                .horario(sucursal.getHorario())
                .activo(sucursal.getActivo())
                .cantidadUsuarios(cantidadUsuarios)
                .cajas(cajas.stream().map(this::toResponse).toList())
                .build();
    }

    public Caja toEntity(Sucursal sucursal, CajaRequest request) {

        return Caja.builder()
                .sucursal(sucursal)
                .nombre(request.getNombre().trim())
                .codigo(request.getCodigo().trim().toUpperCase())
                .activo(request.getActivo() == null || request.getActivo())
                .build();
    }

    public void updateEntity(Caja caja, CajaRequest request) {

        caja.setNombre(request.getNombre().trim());
        caja.setCodigo(request.getCodigo().trim().toUpperCase());
        if (request.getActivo() != null) {
            caja.setActivo(request.getActivo());
        }
    }

    public CajaResponse toResponse(Caja caja) {

        return CajaResponse.builder()
                .id(caja.getId())
                .sucursalId(caja.getSucursal().getId())
                .nombre(caja.getNombre())
                .codigo(caja.getCodigo())
                .activo(caja.getActivo())
                .build();
    }

    private String limpiar(String valor) {

        if (valor == null || valor.isBlank()) {
            return null;
        }
        return valor.trim();
    }
}
