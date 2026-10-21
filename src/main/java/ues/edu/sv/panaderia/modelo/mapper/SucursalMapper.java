package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.response.CajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.SucursalResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;

import java.util.List;

@Component
public class SucursalMapper {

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

    public CajaResponse toResponse(Caja caja) {

        return CajaResponse.builder()
                .id(caja.getId())
                .sucursalId(caja.getSucursal().getId())
                .nombre(caja.getNombre())
                .codigo(caja.getCodigo())
                .activo(caja.getActivo())
                .build();
    }
}
