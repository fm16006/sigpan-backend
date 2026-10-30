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
import ues.edu.sv.panaderia.modelo.dto.request.UnidadMateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.AlertaReordenResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ExistenciaInsumoResponse;
import ues.edu.sv.panaderia.modelo.dto.response.KardexResponse;
import ues.edu.sv.panaderia.modelo.dto.response.LoteResponse;
import ues.edu.sv.panaderia.modelo.dto.response.UnidadMateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.entity.LoteMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MovimientoInventario;
import ues.edu.sv.panaderia.modelo.entity.UnidadMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.LoteMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.MovimientoInventarioRepository;
import ues.edu.sv.panaderia.repository.UnidadMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Consultas de bodega: kardex (HU-12), reorden (HU-13), lotes y vencimientos (HU-65/67), unidades (HU-66). */
@Service
@RequiredArgsConstructor
public class InventarioInsumosService {

    public static final int DIAS_VENCIMIENTO = 7;

    private final MateriaPrimaRepository materiaPrimaRepository;
    private final MovimientoInventarioRepository movimientoRepository;
    private final LoteMateriaPrimaRepository loteRepository;
    private final UnidadMateriaPrimaRepository unidadRepository;
    private final UsuarioRepository usuarioRepository;
    private final InventarioSucursalService inventarioSucursalService;
    private final LogService logService;
    private final Clock reloj;

    @Transactional(readOnly = true)
    public KardexResponse kardex(Integer materiaPrimaId, LocalDate desde, LocalDate hasta) {

        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new SolicitudInvalidaException("La fecha inicial no puede ser posterior a la final");
        }
        MateriaPrima materia = materia(materiaPrimaId);
        List<MovimientoInventario> movimientos = movimientoRepository.cronologicoDeMateria(materiaPrimaId);

        Map<Integer, String> usuarios = usuarioRepository.findAllById(movimientos.stream()
                        .map(MovimientoInventario::getUsuarioId).filter(Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(Usuario::getId, Usuario::getNombre));

        BigDecimal saldo = BigDecimal.ZERO;
        BigDecimal costo = BigDecimal.ZERO;
        BigDecimal saldoInicial = BigDecimal.ZERO;
        BigDecimal costoInicial = BigDecimal.ZERO;
        List<KardexResponse.Fila> filas = new ArrayList<>();

        for (MovimientoInventario m : movimientos) {
            LocalDate dia = m.getFecha().toLocalDate();
            if (hasta != null && dia.isAfter(hasta)) {
                break;
            }
            boolean entrada = TipoMoviento.ENTRADA.name().equals(m.getTipo());
            saldo = entrada ? saldo.add(m.getCantidad()) : saldo.subtract(m.getCantidad());
            costo = m.getCostoFinal() == null ? costo : m.getCostoFinal();

            if (desde != null && dia.isBefore(desde)) {
                saldoInicial = saldo;
                costoInicial = costo;
                continue;
            }
            filas.add(new KardexResponse.Fila(m.getId(), m.getFecha(), m.getTipo(), m.getClase(), m.getDocumento(),
                    m.getMotivo(), entrada ? m.getCantidad() : null, entrada ? null : m.getCantidad(),
                    saldo, costo, valor(saldo, costo), m.getLotes(),
                    m.getUsuarioId() == null ? null : usuarios.get(m.getUsuarioId())));
        }

        return new KardexResponse(materia.getId(), materia.getNombre(), materia.getUnidadMedida(), desde, hasta,
                saldoInicial, valor(saldoInicial, costoInicial), filas, saldo, valor(saldo, costo));
    }

    @Transactional
    public List<AlertaReordenResponse> alertasReorden() {

        inventarioSucursalService.completar();
        Map<Integer, BigDecimal> existencias = inventarioSucursalService.existenciasMaterias();

        return materiaPrimaRepository.findByActivoTrue().stream()
                .map(m -> alerta(m, existencias.getOrDefault(m.getId(), BigDecimal.ZERO)))
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(AlertaReordenResponse::critico).reversed()
                        .thenComparing(AlertaReordenResponse::materiaPrima))
                .toList();
    }

    /** Null si el insumo no llego a su punto de reorden ni a su minimo. */
    static AlertaReordenResponse alerta(MateriaPrima m, BigDecimal existencia) {

        BigDecimal reorden = cero(m.getPuntoReorden());
        BigDecimal minimo = cero(m.getStockMinimo());
        boolean critico = minimo.signum() > 0 && existencia.compareTo(minimo) <= 0;
        boolean enReorden = reorden.signum() > 0 && existencia.compareTo(reorden) <= 0;
        if (!critico && !enReorden) {
            return null;
        }
        BigDecimal base = reorden.max(minimo);
        BigDecimal sugerido = m.getCantidadReorden() != null && m.getCantidadReorden().signum() > 0
                ? m.getCantidadReorden()
                : base.multiply(BigDecimal.TWO).subtract(existencia).max(BigDecimal.ZERO);
        return new AlertaReordenResponse(m.getId(), m.getNombre(), m.getUnidadMedida(), existencia, minimo,
                reorden, sugerido.setScale(3, RoundingMode.CEILING).stripTrailingZeros(), critico);
    }

    @Transactional(readOnly = true)
    public List<LoteResponse> porVencer(Integer dias) {

        int n = dias == null || dias < 0 ? DIAS_VENCIMIENTO : Math.min(dias, 365);
        LocalDate hoy = LocalDate.now(reloj);
        return loteRepository.porVencer(hoy.plusDays(n)).stream().map(l -> lote(l, hoy)).toList();
    }

    @Transactional(readOnly = true)
    public ExistenciaInsumoResponse existencia(Integer materiaPrimaId) {

        MateriaPrima materia = materia(materiaPrimaId);
        LocalDate hoy = LocalDate.now(reloj);
        List<LoteResponse> lotes = loteRepository.conExistencia(materiaPrimaId).stream()
                .map(l -> lote(l, hoy)).toList();
        LocalDate proximo = lotes.stream().map(LoteResponse::fechaVencimiento).filter(Objects::nonNull)
                .min(Comparator.naturalOrder()).orElse(null);
        return new ExistenciaInsumoResponse(materia.getId(), materia.getNombre(), materia.getUnidadMedida(),
                inventarioSucursalService.existenciaMateria(materiaPrimaId), proximo, lotes);
    }

    @Transactional(readOnly = true)
    public List<ExistenciaInsumoResponse> buscarExistencias(String texto) {

        String filtro = texto == null ? "" : quitarTildes(texto.trim().toLowerCase());
        return materiaPrimaRepository.findByActivoTrue().stream()
                .filter(m -> filtro.isEmpty() || quitarTildes(m.getNombre().toLowerCase()).contains(filtro))
                .sorted(Comparator.comparing(MateriaPrima::getNombre))
                .limit(20)
                .map(m -> existencia(m.getId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UnidadMateriaPrimaResponse> unidades(Integer materiaPrimaId) {

        MateriaPrima materia = materia(materiaPrimaId);
        return unidadRepository.findByMateriaPrimaIdOrderByNombre(materiaPrimaId).stream()
                .map(u -> unidad(u, materia)).toList();
    }

    @Transactional
    public UnidadMateriaPrimaResponse agregarUnidad(Integer materiaPrimaId, UnidadMateriaPrimaRequest request)
            throws JsonProcessingException {

        MateriaPrima materia = materia(materiaPrimaId);
        String nombre = request.nombre().trim();
        if (nombre.equalsIgnoreCase(materia.getUnidadMedida())) {
            throw new SolicitudInvalidaException("La unidad base no se agrega como alterna");
        }
        if (unidadRepository.existsByMateriaPrimaIdAndNombreIgnoreCase(materiaPrimaId, nombre)) {
            throw new ConflictoException("El insumo ya tiene la unidad " + nombre);
        }
        UnidadMateriaPrima unidad = unidadRepository.save(UnidadMateriaPrima.builder()
                .materiaPrima(materia).nombre(nombre).factor(request.factor()).build());
        logService.registrarCambio(TipoEvento.REGISTRO_INFORMACION.name(),
                "unidad alterna " + nombre + " para " + materia.getNombre(), null,
                Map.of("unidad", nombre, "factor", request.factor()));
        return unidad(unidad, materia);
    }

    @Transactional
    public void quitarUnidad(Integer materiaPrimaId, Integer unidadId) {

        UnidadMateriaPrima unidad = unidadRepository.findById(unidadId)
                .filter(u -> u.getMateriaPrima().getId().equals(materiaPrimaId))
                .orElseThrow(() -> new RecursoNoEncontradoException("La unidad no existe"));
        unidadRepository.delete(unidad);
    }

    static String quitarTildes(String texto) {
        return java.text.Normalizer.normalize(texto, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    private MateriaPrima materia(Integer id) {
        return materiaPrimaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La materia prima no existe"));
    }

    private static LoteResponse lote(LoteMateriaPrima l, LocalDate hoy) {
        MateriaPrima m = l.getMateriaPrima();
        return new LoteResponse(l.getId(), m.getId(), m.getNombre(), m.getUnidadMedida(), l.getNumero(),
                l.getFechaVencimiento(),
                l.getFechaVencimiento() == null ? null : ChronoUnit.DAYS.between(hoy, l.getFechaVencimiento()),
                l.getCantidadInicial(), l.getCantidad());
    }

    private static UnidadMateriaPrimaResponse unidad(UnidadMateriaPrima u, MateriaPrima m) {
        return new UnidadMateriaPrimaResponse(u.getId(), m.getId(), u.getNombre(), u.getFactor(), m.getUnidadMedida());
    }

    private static BigDecimal valor(BigDecimal saldo, BigDecimal costo) {
        return saldo.multiply(costo).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }
}
