package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.UsuarioActual;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.dto.response.FormulaVersionResponse;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.FormulaDetalle;
import ues.edu.sv.panaderia.modelo.entity.FormulaVersion;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Produccion;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.FormulaDetalleRepository;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.repository.FormulaVersionRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.ProduccionRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * HU-17: cada cambio de la formula deja una version con su fecha de vigencia. Los cambios seguidos del mismo
 * usuario (encabezado e insumos guardados uno tras otro) se juntan en una sola version si ninguna produccion
 * la uso todavia.
 */
@Service
@RequiredArgsConstructor
public class FormulaVersionService {

    static final Duration VENTANA_EDICION = Duration.ofMinutes(10);

    private final FormulaVersionRepository versionRepository;
    private final FormulaRepository formulaRepository;
    private final FormulaDetalleRepository detalleRepository;
    private final ProduccionRepository produccionRepository;
    private final UsuarioRepository usuarioRepository;
    private final MateriaPrimaRepository materiaPrimaRepository;
    private final ObjectMapper objectMapper;
    private final Clock reloj;

    /** Guarda la formula como esta ahora; devuelve el numero de version vigente. */
    @Transactional
    public int registrar(Formula formula) throws JsonProcessingException {

        String contenido = objectMapper.writeValueAsString(contenido(formula));
        LocalDateTime ahora = LocalDateTime.now(reloj);
        Integer usuario = UsuarioActual.id().orElse(null);

        FormulaVersion ultima = versionRepository.findFirstByFormulaIdOrderByVersionDesc(formula.getId()).orElse(null);
        if (ultima != null && ultima.getContenido().equals(contenido)) {
            return ultima.getVersion();
        }
        if (ultima != null && Objects.equals(ultima.getUsuarioId(), usuario)
                && Duration.between(ultima.getVigenteDesde(), ahora).compareTo(VENTANA_EDICION) < 0
                && !produccionRepository.existsByFormulaIdAndFormulaVersion(formula.getId(), ultima.getVersion())) {
            ultima.setContenido(contenido);
            return ultima.getVersion();
        }

        int siguiente = ultima == null ? 1 : ultima.getVersion() + 1;
        versionRepository.save(FormulaVersion.builder()
                .formula(formula)
                .version(siguiente)
                .vigenteDesde(ahora)
                .contenido(contenido)
                .usuarioId(usuario)
                .build());
        formula.setVersion(siguiente);
        return siguiente;
    }

    @Transactional(readOnly = true)
    public List<FormulaVersionResponse> listar(Integer formulaId) throws JsonProcessingException {

        if (!formulaRepository.existsById(formulaId)) {
            throw new RecursoNoEncontradoException("La fórmula no existe");
        }
        List<FormulaVersion> versiones = versionRepository.findByFormulaIdOrderByVersionDesc(formulaId);
        Map<Integer, String> usuarios = usuarioRepository.findAllById(versiones.stream()
                        .map(FormulaVersion::getUsuarioId).filter(Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(Usuario::getId, Usuario::getNombre));

        List<FormulaVersionResponse> respuesta = new ArrayList<>();
        LocalDateTime hasta = null;
        for (int i = 0; i < versiones.size(); i++) {
            FormulaVersion v = versiones.get(i);
            respuesta.add(new FormulaVersionResponse(formulaId, v.getVersion(), v.getVigenteDesde(), hasta, i == 0,
                    v.getUsuarioId() == null ? null : usuarios.get(v.getUsuarioId()),
                    objectMapper.readValue(v.getContenido(), FormulaVersionResponse.Contenido.class)));
            hasta = v.getVigenteDesde();
        }
        return respuesta;
    }

    /**
     * DEF-23 (HU-17): la formula con que se confirmo la orden, armada con el contenido guardado de su version.
     * Es una copia suelta (no se guarda ni toca la formula de hoy) para descargar, verificar y costear la orden.
     * Las ordenes sin version (anteriores a V37) siguen con la formula actual.
     */
    @Transactional(readOnly = true)
    public Formula formulaConfirmada(Produccion produccion) {

        return formulaEnVersion(produccion.getFormula(), produccion.getFormulaVersion());
    }

    /** La formula tal como estaba en esa version; la actual si no se indica version o no se guardo. */
    @Transactional(readOnly = true)
    public Formula formulaEnVersion(Formula actual, Integer version) {

        Optional<FormulaVersionResponse.Contenido> guardado = contenidoDe(actual.getId(), version);
        if (guardado.isEmpty()) {
            return actual;
        }
        FormulaVersionResponse.Contenido contenido = guardado.get();

        Formula foto = Formula.builder()
                .id(actual.getId())
                .producto(actual.getProducto())
                .nombre(contenido.nombre() == null ? actual.getNombre() : contenido.nombre())
                .descripcion(actual.getDescripcion())
                .cantidadProduccion(plano(contenido.cantidadProduccion()))
                .porcentajeMerma(contenido.porcentajeMerma() == null ? BigDecimal.ZERO : plano(contenido.porcentajeMerma()))
                .version(version)
                .activo(actual.getActivo())
                .build();

        List<FormulaVersionResponse.Insumo> insumos = contenido.detalles() == null ? List.of() : contenido.detalles();
        Map<Integer, MateriaPrima> materias = materiaPrimaRepository.findAllById(insumos.stream()
                        .map(FormulaVersionResponse.Insumo::materiaPrimaId).distinct().toList())
                .stream().collect(Collectors.toMap(MateriaPrima::getId, Function.identity()));
        for (FormulaVersionResponse.Insumo insumo : insumos) {
            MateriaPrima materia = materias.get(insumo.materiaPrimaId());
            if (materia == null) {
                throw new ConflictoException("El insumo '" + insumo.materiaPrima() + "' de la versión " + version
                        + " de la fórmula '" + foto.getNombre() + "' ya no existe");
            }
            foto.getDetalles().add(FormulaDetalle.builder()
                    .formula(foto)
                    .materiaPrima(materia)
                    .cantidad(plano(insumo.cantidad()))
                    .unidadMedida(insumo.unidadMedida())
                    .build());
        }
        return foto;
    }

    /** Unidades por lote de la formula en esa version (la actual si no hay version guardada). */
    @Transactional(readOnly = true)
    public BigDecimal rendimientoEnVersion(Formula actual, Integer version) {

        return contenidoDe(actual.getId(), version)
                .map(c -> plano(c.cantidadProduccion()))
                .orElse(actual.getCantidadProduccion());
    }

    /** El contenido se guarda sin ceros a la derecha (20 queda como 2E+1): se vuelve a escala normal. */
    private static BigDecimal plano(BigDecimal valor) {

        return valor == null || valor.scale() >= 0 ? valor : valor.setScale(0);
    }

    private Optional<FormulaVersionResponse.Contenido> contenidoDe(Integer formulaId, Integer version) {

        if (version == null) {
            return Optional.empty();
        }
        return versionRepository.findByFormulaIdAndVersion(formulaId, version).map(v -> {
            try {
                return objectMapper.readValue(v.getContenido(), FormulaVersionResponse.Contenido.class);
            } catch (JsonProcessingException ex) {
                throw new IllegalStateException("La versión " + version + " de la fórmula " + formulaId
                        + " no se puede leer", ex);
            }
        });
    }

    private FormulaVersionResponse.Contenido contenido(Formula formula) {

        List<FormulaVersionResponse.Insumo> insumos = detalleRepository.findByFormulaId(formula.getId()).stream()
                .map(d -> new FormulaVersionResponse.Insumo(d.getMateriaPrima().getId(),
                        d.getMateriaPrima().getNombre(), d.getCantidad().stripTrailingZeros(), d.getUnidadMedida()))
                .sorted(Comparator.comparing(FormulaVersionResponse.Insumo::materiaPrima))
                .toList();
        return new FormulaVersionResponse.Contenido(formula.getNombre(),
                formula.getCantidadProduccion() == null ? null : formula.getCantidadProduccion().stripTrailingZeros(),
                formula.getPorcentajeMerma() == null ? null : formula.getPorcentajeMerma().stripTrailingZeros(),
                insumos);
    }
}
