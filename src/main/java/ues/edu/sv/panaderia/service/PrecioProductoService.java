package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.UsuarioActual;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.dto.response.PrecioProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.PrecioProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.PrecioProductoRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** HU-06: cada cambio de precio cierra el anterior y abre uno nuevo. */
@Service
@RequiredArgsConstructor
public class PrecioProductoService {

    private final PrecioProductoRepository precioRepository;
    private final ProductoRepository productoRepository;
    private final UsuarioRepository usuarioRepository;
    private final Clock reloj;

    @Transactional
    public void registrar(Producto producto) {

        LocalDateTime ahora = LocalDateTime.now(reloj);
        var vigente = precioRepository.findFirstByProductoIdAndVigenteHastaIsNull(producto.getId());
        if (vigente.isPresent()) {
            if (vigente.get().getPrecio().compareTo(producto.getPrecio()) == 0) {
                return;
            }
            vigente.get().setVigenteHasta(ahora);
            precioRepository.saveAndFlush(vigente.get());
        }
        precioRepository.save(PrecioProducto.builder()
                .producto(producto)
                .precio(producto.getPrecio())
                .vigenteDesde(ahora)
                .usuarioId(UsuarioActual.id().orElse(null))
                .build());
    }

    @Transactional(readOnly = true)
    public List<PrecioProductoResponse> historial(Integer productoId) {

        if (!productoRepository.existsById(productoId)) {
            throw new RecursoNoEncontradoException("El producto no existe");
        }
        List<PrecioProducto> precios = precioRepository.findByProductoIdOrderByVigenteDesdeDesc(productoId);
        Map<Integer, String> usuarios = usuarioRepository.findAllById(precios.stream()
                        .map(PrecioProducto::getUsuarioId).filter(Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(Usuario::getId, Usuario::getNombre));
        return precios.stream()
                .map(p -> new PrecioProductoResponse(p.getId(), p.getPrecio(), p.getVigenteDesde(), p.getVigenteHasta(),
                        p.getVigenteHasta() == null,
                        p.getUsuarioId() == null ? null : usuarios.get(p.getUsuarioId())))
                .toList();
    }
}
