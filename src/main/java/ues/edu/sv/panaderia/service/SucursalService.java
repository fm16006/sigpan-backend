package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.response.SucursalResponse;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.mapper.SucursalMapper;
import ues.edu.sv.panaderia.repository.CajaRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

/**
 * Lectura de la sucursal de la panaderia (la principal, la unica en operacion) y sus cajas activas.
 */
@Service
@RequiredArgsConstructor
public class SucursalService {

    private final InventarioSucursalService inventarioSucursalService;
    private final CajaRepository cajaRepository;
    private final UsuarioRepository usuarioRepository;
    private final SucursalMapper sucursalMapper;

    /** La sucursal con sus cajas activas (para abrir el punto de venta). */
    @Transactional(readOnly = true)
    public SucursalResponse miSucursal() {

        Sucursal sucursal = inventarioSucursalService.principal();

        return sucursalMapper.toResponse(sucursal,
                usuarioRepository.countBySucursalIdAndActivoTrue(sucursal.getId()),
                cajaRepository.findBySucursalIdAndActivoTrueOrderByIdAsc(sucursal.getId()));
    }
}
