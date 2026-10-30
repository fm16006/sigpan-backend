package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.UsuarioActual;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.dto.response.FormulaVersionResponse;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.FormulaVersion;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.FormulaDetalleRepository;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.repository.FormulaVersionRepository;
import ues.edu.sv.panaderia.repository.ProduccionRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
