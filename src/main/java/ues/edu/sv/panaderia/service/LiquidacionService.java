package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.LiquidacionRequest;
import ues.edu.sv.panaderia.modelo.dto.response.LiquidacionResponse;
import ues.edu.sv.panaderia.modelo.entity.Liquidacion;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.repository.LiquidacionRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/** HU-28: reglas de liquidacion por sobreproduccion. */
@Service
@RequiredArgsConstructor
public class LiquidacionService {

    private final LiquidacionRepository liquidacionRepository;
    private final ProductoRepository productoRepository;
    private final InventarioSucursalService inventarioSucursalService;
    private final LogService logService;
    private final Clock reloj;

    @Transactional(readOnly = true)
    public List<LiquidacionResponse> listar() {

        return liquidacionRepository.findAll().stream().map(this::respuesta).toList();
    }

    @Transactional
    public LiquidacionResponse crear(LiquidacionRequest request) throws JsonProcessingException {

        Liquidacion liquidacion = new Liquidacion();
        aplicar(liquidacion, request);
        liquidacionRepository.save(liquidacion);
        logService.registrarCambio(TipoEvento.REGISTRO_INFORMACION.name(),
                "se creo la liquidacion " + liquidacion.getId(), null, valores(liquidacion));
        return respuesta(liquidacion);
    }

    @Transactional
    public LiquidacionResponse actualizar(Integer id, LiquidacionRequest request) throws JsonProcessingException {

        Liquidacion liquidacion = buscar(id);
        Map<String, Object> antes = valores(liquidacion);
        aplicar(liquidacion, request);
        logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se actualizo la liquidacion " + id, antes, valores(liquidacion));
        return respuesta(liquidacion);
    }

    @Transactional
    public void desactivar(Integer id) throws JsonProcessingException {

        Liquidacion liquidacion = buscar(id);
        Map<String, Object> antes = valores(liquidacion);
        liquidacion.setActivo(false);
        logService.registrarCambio(TipoEvento.ELIMINAR_INFORMACION.name(),
                "se desactivo la liquidacion " + id, antes, valores(liquidacion));
    }

    private void aplicar(Liquidacion liquidacion, LiquidacionRequest request) {

        if (!request.getHoraInicio().isBefore(request.getHoraFin())) {
            throw new SolicitudInvalidaException("La hora de inicio debe ser anterior a la de cierre.");
        }
        Producto producto = productoRepository.findById(request.getProductoId())
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe."));
        boolean activo = request.getActivo() == null || request.getActivo();

        if (activo) {
            liquidacionRepository.findFirstByProductoIdAndActivoTrue(producto.getId())
                    .filter(otra -> !otra.getId().equals(liquidacion.getId()))
                    .ifPresent(otra -> {
                        throw new ConflictoException("'" + producto.getNombre()
                                + "' ya tiene una liquidación activa (#" + otra.getId() + ").");
                    });
        }

        liquidacion.setProducto(producto);
        liquidacion.setUmbral(request.getUmbral());
        liquidacion.setHoraInicio(request.getHoraInicio());
        liquidacion.setHoraFin(request.getHoraFin());
        liquidacion.setPorcentaje(request.getPorcentaje());
        liquidacion.setPrioridad(request.getPrioridad() == null ? 0 : request.getPrioridad());
        liquidacion.setActivo(activo);
    }

    private Liquidacion buscar(Integer id) {

        return liquidacionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La liquidación no existe."));
    }

    private LiquidacionResponse respuesta(Liquidacion l) {

        BigDecimal existencia = inventarioSucursalService.existenciaProducto(l.getProducto().getId());
        return LiquidacionResponse.builder()
                .id(l.getId())
                .productoId(l.getProducto().getId())
                .producto(l.getProducto().getNombre())
                .umbral(l.getUmbral())
                .horaInicio(l.getHoraInicio())
                .horaFin(l.getHoraFin())
                .porcentaje(l.getPorcentaje())
                .prioridad(l.getPrioridad())
                .activo(l.getActivo())
                .existencia(existencia.intValue())
                .vigente(MotorPromocionesService.unidadesSobrantes(l, LocalTime.now(reloj), existencia) > 0)
                .build();
    }

    private static Map<String, Object> valores(Liquidacion l) {

        return Map.of("producto", l.getProducto().getId(), "umbral", l.getUmbral(),
                "horaInicio", l.getHoraInicio().toString(), "horaFin", l.getHoraFin().toString(),
                "porcentaje", l.getPorcentaje(), "activo", l.getActivo());
    }
}
