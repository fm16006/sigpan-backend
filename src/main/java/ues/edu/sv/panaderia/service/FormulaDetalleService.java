package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;

import ues.edu.sv.panaderia.excepcion.ConflictoException;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.dto.request.FormulaDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.response.FormulaDetalleResponse;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.FormulaDetalle;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.mapper.FormulaDetalleMapper;
import ues.edu.sv.panaderia.repository.FormulaDetalleRepository;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FormulaDetalleService {

    private final FormulaDetalleRepository formulaDetalleRepository;
    private final FormulaRepository formulaRepository;
    private final MateriaPrimaRepository materiaPrimaRepository;
    private final FormulaDetalleMapper formulaDetalleMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final FormulaVersionService versionService;

    @Transactional
    public FormulaDetalleResponse crear(
            FormulaDetalleRequest request
    ) throws JsonProcessingException {

        Formula formula = formulaRepository.findById(
                request.getFormulaId()
        ).orElseThrow(() -> new RecursoNoEncontradoException("La fórmula no existe"));

        MateriaPrima materiaPrima = materiaPrimaRepository.findById(
                request.getMateriaPrimaId()
        ).orElseThrow(() -> new RecursoNoEncontradoException("La materia prima no existe"));

        validarInsumo(formula, materiaPrima, 0);
        validarUnidad(request, materiaPrima);

        FormulaDetalle detalle = formulaDetalleMapper.toEntity(
                request,
                formula,
                materiaPrima
        );

        detalle = formulaDetalleRepository.save(detalle);
        versionService.registrar(formula);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(), "se ha agregado informacion a la formula "+formula.getNombre(),
                objectMapper.writeValueAsString(formulaDetalleMapper.toResponse(detalle)));
        return formulaDetalleMapper.toResponse(detalle);
    }

    @Transactional(readOnly = true)
    public List<FormulaDetalleResponse> listar() {

        return formulaDetalleRepository.findAll()
                .stream()
                .map(formulaDetalleMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public FormulaDetalleResponse buscarPorId(
            Integer id
    ) {

        FormulaDetalle detalle = formulaDetalleRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El detalle de fórmula no existe"));

        return formulaDetalleMapper.toResponse(detalle);
    }

    @Transactional(readOnly = true)
    public List<FormulaDetalleResponse> listarPorFormula(
            Integer formulaId
    ) {

        return formulaDetalleRepository.findByFormulaId(formulaId)
                .stream()
                .map(formulaDetalleMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<FormulaDetalleResponse> listarPorMateriaPrima(
            Integer materiaPrimaId
    ) {

        return formulaDetalleRepository
                .findByMateriaPrimaId(materiaPrimaId)
                .stream()
                .map(formulaDetalleMapper::toResponse)
                .toList();
    }

    @Transactional
    public FormulaDetalleResponse actualizar(
            Integer id,
            FormulaDetalleRequest request
    ) throws JsonProcessingException {

        FormulaDetalle detalle =
                formulaDetalleRepository.findById(id)
                        .orElseThrow(() -> new RecursoNoEncontradoException("El detalle de fórmula no existe"));

        Formula formula = formulaRepository.findById(
                request.getFormulaId()
        ).orElseThrow(() -> new RecursoNoEncontradoException("La fórmula no existe"));

        MateriaPrima materiaPrima =
                materiaPrimaRepository.findById(
                        request.getMateriaPrimaId()
                ).orElseThrow(() -> new RecursoNoEncontradoException("La materia prima no existe"));

        validarInsumo(formula, materiaPrima, detalle.getId());
        validarUnidad(request, materiaPrima);

        formulaDetalleMapper.updateEntity(
                detalle,
                request,
                formula,
                materiaPrima
        );

        detalle = formulaDetalleRepository.save(detalle);
        versionService.registrar(formula);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(), "se ha actualizado la formula "+formula.getNombre(),objectMapper.writeValueAsString(formulaDetalleMapper.toResponse(detalle)));
        return formulaDetalleMapper.toResponse(detalle);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        FormulaDetalle detalle =
                formulaDetalleRepository.findById(id)
                        .orElseThrow(() -> new RecursoNoEncontradoException("El detalle de fórmula no existe"));
        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(), "se ha eliminado un detalle de formula "+detalle.getFormula().getNombre(),objectMapper.writeValueAsString(formulaDetalleMapper.toResponse(detalle)));
        Formula formula = detalle.getFormula();
        formulaDetalleRepository.delete(detalle);
        formulaDetalleRepository.flush();
        versionService.registrar(formula);
    }

    private void validarInsumo(Formula formula, MateriaPrima materiaPrima, Integer detalleId) {

        if (!Boolean.TRUE.equals(materiaPrima.getActivo())) {
            throw new SolicitudInvalidaException("La materia prima '" + materiaPrima.getNombre() + "' esta inactiva");
        }
        if (formulaDetalleRepository.existsByFormulaIdAndMateriaPrimaIdAndIdNot(
                formula.getId(), materiaPrima.getId(), detalleId)) {
            throw new ConflictoException("La formula ya contiene la materia prima '" + materiaPrima.getNombre() + "'");
        }
    }

    /** No hay conversion entre unidades: la unidad debe ser la base del insumo (sin distinguir mayusculas). */
    private void validarUnidad(FormulaDetalleRequest request, MateriaPrima materiaPrima) {
        String unidad = request.getUnidadMedida() == null ? "" : request.getUnidadMedida().trim();
        String base = materiaPrima.getUnidadMedida();
        if (!unidad.equalsIgnoreCase(base == null ? "" : base.trim())) {
            throw new SolicitudInvalidaException("La unidad '" + unidad
                    + "' no es compatible con la unidad base del insumo '" + base + "'");
        }
    }
}
