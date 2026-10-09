package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.request.VentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.mapper.VentaMapper;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class VentaService {

    private final VentaRepository ventaRepository;
    private final UsuarioRepository usuarioRepository;
    private final VentaMapper ventaMapper;

    @Transactional
    public VentaResponse crear(VentaRequest request) {

        Usuario usuario = null;

        if (request.getUsuarioId() != null) {
            usuario = usuarioRepository.findById(request.getUsuarioId())
                    .orElseThrow(() ->
                            new RuntimeException("El usuario no existe"));
        }

        Venta venta = ventaMapper.toEntity(request, usuario);

        venta = ventaRepository.save(venta);

        return ventaMapper.toResponse(venta);
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listar() {

        return ventaRepository.findAll()
                .stream()
                .map(ventaMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public VentaResponse buscarPorId(Integer id) {

        Venta venta = ventaRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("La venta no existe"));

        return ventaMapper.toResponse(venta);
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listarPorUsuario(Integer usuarioId) {

        return ventaRepository.findByUsuarioId(usuarioId)
                .stream()
                .map(ventaMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listarPorTipo(String tipo) {

        return ventaRepository.findByTipo(tipo)
                .stream()
                .map(ventaMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listarPorEstado(String estado) {

        return ventaRepository.findByEstado(estado)
                .stream()
                .map(ventaMapper::toResponse)
                .toList();
    }

    @Transactional
    public VentaResponse cambiarEstado(
            Integer id,
            String estado
    ) {

        Venta venta = ventaRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("La venta no existe"));

        venta.setEstado(estado);

        venta = ventaRepository.save(venta);

        return ventaMapper.toResponse(venta);
    }
}
