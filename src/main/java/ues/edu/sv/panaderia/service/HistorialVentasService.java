package ues.edu.sv.panaderia.service;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.response.PaginaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResumenResponse;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.repository.VentaRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * HU-69: historial de ventas de mostrador, pedidos en linea y encargos, del mas reciente al mas antiguo y paginado.
 * Lo que cada rol ve lo decide el servidor: el cajero, sus ventas de mostrador; el despachador, los pedidos;
 * administracion y auditoria, todo.
 */
@Service
@RequiredArgsConstructor
public class HistorialVentasService {

    private static final List<String> TIPOS = List.of(
            VentaService.TIPO_MOSTRADOR, VentaService.TIPO_EN_LINEA, VentaService.TIPO_ENCARGO);
    private static final List<String> PEDIDOS = List.of(VentaService.TIPO_EN_LINEA, VentaService.TIPO_ENCARGO);

    private final VentaRepository ventaRepository;

    /** Filtros del historial; todos opcionales. */
    public record Filtros(LocalDate desde, LocalDate hasta, String tipo, String estado, Integer cajeroId,
                          Integer cajaId, String cliente, Integer numero) {
    }

    @Transactional(readOnly = true)
    public PaginaResponse<VentaResumenResponse> historial(Filtros filtros, int pagina, int tamano,
                                                          Integer sesionUsuarioId, String rol) {

        if (filtros.desde() != null && filtros.hasta() != null && filtros.hasta().isBefore(filtros.desde())) {
            throw new SolicitudInvalidaException("La fecha final no puede ser anterior a la inicial.");
        }
        String tipo = filtros.tipo() == null || filtros.tipo().isBlank() ? null
                : filtros.tipo().trim().toUpperCase(Locale.ROOT);
        if (tipo != null && !TIPOS.contains(tipo)) {
            throw new SolicitudInvalidaException("El canal debe ser MOSTRADOR, EN_LINEA o ENCARGO.");
        }

        Specification<Venta> filtro = (venta, consulta, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            Join<Venta, Usuario> usuario = venta.join("usuario", JoinType.LEFT);

            // Alcance por rol (criterio 5).
            if (Roles.CAJERO.equals(rol)) {
                condiciones.add(cb.equal(venta.get("tipo"), VentaService.TIPO_MOSTRADOR));
                condiciones.add(cb.equal(usuario.get("id"), sesionUsuarioId));
            } else if (Roles.DESPACHADOR.equals(rol)) {
                condiciones.add(venta.get("tipo").in(PEDIDOS));
            }

            if (filtros.desde() != null) {
                condiciones.add(cb.greaterThanOrEqualTo(venta.<LocalDateTime>get("fecha"), filtros.desde().atStartOfDay()));
            }
            if (filtros.hasta() != null) {
                condiciones.add(cb.lessThan(venta.<LocalDateTime>get("fecha"), filtros.hasta().plusDays(1).atStartOfDay()));
            }
            if (tipo != null) {
                condiciones.add(cb.equal(venta.get("tipo"), tipo));
            }
            if (filtros.estado() != null && !filtros.estado().isBlank()) {
                condiciones.add(cb.equal(venta.get("estado"), filtros.estado().trim().toUpperCase(Locale.ROOT)));
            }
            if (filtros.cajeroId() != null) {
                // En mostrador el usuario de la venta es el cajero; en los pedidos, el cliente.
                condiciones.add(cb.equal(venta.get("tipo"), VentaService.TIPO_MOSTRADOR));
                condiciones.add(cb.equal(usuario.get("id"), filtros.cajeroId()));
            }
            if (filtros.cajaId() != null) {
                condiciones.add(cb.equal(venta.get("caja").get("id"), filtros.cajaId()));
            }
            if (filtros.cliente() != null && !filtros.cliente().isBlank()) {
                String patron = "%" + filtros.cliente().trim().toLowerCase(Locale.ROOT) + "%";
                condiciones.add(venta.get("tipo").in(PEDIDOS));
                condiciones.add(cb.or(cb.like(cb.lower(usuario.get("nombre")), patron),
                        cb.like(cb.lower(usuario.get("email")), patron)));
            }
            if (filtros.numero() != null) {
                condiciones.add(cb.equal(venta.get("id"), filtros.numero()));
            }
            return cb.and(condiciones.toArray(new Predicate[0]));
        };

        PageRequest pedido = PageRequest.of(Math.max(0, pagina), Math.min(Math.max(1, tamano), 100),
                Sort.by(Sort.Direction.DESC, "fecha").and(Sort.by(Sort.Direction.DESC, "id")));
        return PaginaResponse.de(ventaRepository.findAll(filtro, pedido), HistorialVentasService::resumen);
    }

    static VentaResumenResponse resumen(Venta venta) {

        boolean mostrador = VentaService.TIPO_MOSTRADOR.equals(venta.getTipo());
        String nombre = venta.getUsuario() != null ? venta.getUsuario().getNombre() : null;
        return VentaResumenResponse.builder()
                .id(venta.getId())
                .tipo(venta.getTipo())
                .estado(venta.getEstado())
                .fecha(venta.getFecha())
                .total(venta.getTotal())
                .metodoPago(venta.getMetodoPago())
                .cajaId(venta.getCaja() != null ? venta.getCaja().getId() : null)
                .caja(venta.getCaja() != null ? venta.getCaja().getNombre() : null)
                .turnoId(venta.getTurno() != null ? venta.getTurno().getId() : null)
                .cajero(mostrador ? nombre : null)
                .cliente(mostrador ? null : nombre)
                .modalidad(venta.getModalidad())
                .encargo(venta.getEncargo())
                .numeroControl(venta.getNumeroControl())
                .build();
    }
}
