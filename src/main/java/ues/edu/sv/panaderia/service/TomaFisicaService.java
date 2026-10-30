package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.config.TipoMoviento;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.ConteoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.response.TomaFisicaResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.TomaFisica;
import ues.edu.sv.panaderia.modelo.entity.TomaFisicaDetalle;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.TomaFisicaRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** HU-54: toma fisica guiada; al cerrarla se ajusta cada diferencia. */
@Service
@RequiredArgsConstructor
public class TomaFisicaService {

    private final TomaFisicaRepository tomaRepository;
    private final MateriaPrimaRepository materiaPrimaRepository;
    private final UsuarioRepository usuarioRepository;
    private final InventarioSucursalService inventarioSucursalService;
    private final MovimientoInventarioService movimientoService;
    private final LogService logService;
    private final Clock reloj;

    @Transactional
    public TomaFisicaResponse abrir(String observacion, Integer usuarioId) throws JsonProcessingException {

        if (tomaRepository.findFirstByEstado(TomaFisica.ABIERTA).isPresent()) {
            throw new ConflictoException("Ya hay una toma física abierta: ciérrela o anúlela antes.");
        }
        inventarioSucursalService.completar();
        Map<Integer, BigDecimal> existencias = inventarioSucursalService.existenciasMaterias();

        TomaFisica toma = TomaFisica.builder()
                .fecha(LocalDateTime.now(reloj))
                .usuario(usuarioId == null ? null : usuarioRepository.findById(usuarioId).orElse(null))
                .observacion(observacion == null || observacion.isBlank() ? null : observacion.trim())
                .build();
        materiaPrimaRepository.findByActivoTrue().stream()
                .sorted(Comparator.comparing(MateriaPrima::getNombre))
                .forEach(m -> toma.getDetalles().add(TomaFisicaDetalle.builder()
                        .toma(toma)
                        .materiaPrima(m)
                        .saldoSistema(existencias.getOrDefault(m.getId(), BigDecimal.ZERO))
                        .build()));
        if (toma.getDetalles().isEmpty()) {
            throw new SolicitudInvalidaException("No hay insumos activos para contar.");
        }
        TomaFisica guardada = tomaRepository.save(toma);
        logService.registrarCambio(TipoEvento.REGISTRO_INFORMACION.name(),
                "se abrio la toma fisica " + guardada.getId(), null,
                Map.of("insumos", guardada.getDetalles().size()));
        return respuesta(guardada);
    }

    @Transactional(readOnly = true)
    public List<TomaFisicaResponse> listar() {
        return tomaRepository.findAllByOrderByFechaDesc().stream().map(this::respuesta).toList();
    }

    @Transactional(readOnly = true)
    public TomaFisicaResponse buscar(Integer id) {
        return respuesta(toma(id));
    }

    @Transactional
    public TomaFisicaResponse registrarConteos(Integer id, List<ConteoRequest> conteos) {

        TomaFisica toma = abierta(id);
        Map<Integer, TomaFisicaDetalle> porMateria = toma.getDetalles().stream()
                .collect(Collectors.toMap(d -> d.getMateriaPrima().getId(), Function.identity()));
        for (ConteoRequest conteo : conteos) {
            TomaFisicaDetalle detalle = porMateria.get(conteo.materiaPrimaId());
            if (detalle == null) {
                throw new SolicitudInvalidaException("El insumo " + conteo.materiaPrimaId() + " no está en la toma");
            }
            if (conteo.contado() != null && conteo.contado().signum() < 0) {
                throw new SolicitudInvalidaException("Lo contado no puede ser negativo");
            }
            detalle.setContado(conteo.contado());
        }
        return respuesta(toma);
    }

    /** Ajusta el inventario a lo contado: la diferencia se calcula contra el saldo al cerrar. */
    @Transactional
    public TomaFisicaResponse cerrar(Integer id) throws JsonProcessingException {

        TomaFisica toma = abierta(id);
        if (toma.getDetalles().stream().noneMatch(d -> d.getContado() != null)) {
            throw new SolicitudInvalidaException("Cuente al menos un insumo antes de cerrar la toma.");
        }
        int ajustes = 0;
        for (TomaFisicaDetalle detalle : toma.getDetalles()) {
            if (detalle.getContado() == null) {
                continue;
            }
            InventarioMateriaPrima inventario = inventarioSucursalService.materiaEn(detalle.getMateriaPrima());
            BigDecimal diferencia = detalle.getContado().subtract(inventario.getCantidad());
            if (diferencia.signum() == 0) {
                continue;
            }
            MovimientoInventarioRequest ajuste = new MovimientoInventarioRequest();
            ajuste.setInventarioId(inventario.getId());
            ajuste.setTipo(diferencia.signum() > 0 ? TipoMoviento.ENTRADA.name() : TipoMoviento.SALIDA.name());
            ajuste.setCantidad(diferencia.abs());
            ajuste.setClase(MovimientoInventarioService.TOMA_FISICA);
            ajuste.setDocumento("TF-" + toma.getId());
            ajuste.setMotivo("Toma física #" + toma.getId());
            ajuste.setCostoInicial(movimientoService.costoVigenteMateria(inventario.getId()));
            movimientoService.registrarAjuste(ajuste);
            ajustes++;
        }
        toma.setEstado(TomaFisica.CERRADA);
        toma.setFechaCierre(LocalDateTime.now(reloj));
        logService.registrarCambio(TipoEvento.AJUSTE_INVENTARIO.name(),
                "se cerro la toma fisica " + toma.getId() + " con " + ajustes + " ajuste(s)",
                Map.of("estado", TomaFisica.ABIERTA), Map.of("estado", TomaFisica.CERRADA, "ajustes", ajustes));
        return respuesta(toma);
    }

    @Transactional
    public TomaFisicaResponse anular(Integer id) {

        TomaFisica toma = abierta(id);
        toma.setEstado(TomaFisica.ANULADA);
        toma.setFechaCierre(LocalDateTime.now(reloj));
        return respuesta(toma);
    }

    private TomaFisica abierta(Integer id) {
        TomaFisica toma = toma(id);
        if (!TomaFisica.ABIERTA.equals(toma.getEstado())) {
            throw new ConflictoException("La toma física ya está " + toma.getEstado().toLowerCase() + ".");
        }
        return toma;
    }

    private TomaFisica toma(Integer id) {
        return tomaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La toma física no existe"));
    }

    private TomaFisicaResponse respuesta(TomaFisica toma) {

        BigDecimal total = BigDecimal.ZERO;
        int contados = 0;
        List<TomaFisicaResponse.Linea> lineas = new java.util.ArrayList<>();
        for (TomaFisicaDetalle d : toma.getDetalles()) {
            MateriaPrima m = d.getMateriaPrima();
            BigDecimal diferencia = d.diferencia();
            BigDecimal costo = cero(m.getPrecio());
            BigDecimal valor = diferencia == null ? null : diferencia.multiply(costo).setScale(2, RoundingMode.HALF_UP);
            if (diferencia != null) {
                contados++;
                total = total.add(valor);
            }
            lineas.add(new TomaFisicaResponse.Linea(d.getId(), m.getId(), m.getNombre(), m.getUnidadMedida(),
                    d.getSaldoSistema(), d.getContado(), diferencia, costo, valor));
        }
        return new TomaFisicaResponse(toma.getId(), toma.getFecha(), toma.getFechaCierre(), toma.getEstado(),
                toma.getUsuario() == null ? null : toma.getUsuario().getNombre(), toma.getObservacion(),
                contados, total, lineas);
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }
}
