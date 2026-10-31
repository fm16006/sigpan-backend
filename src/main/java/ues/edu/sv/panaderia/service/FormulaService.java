package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import ues.edu.sv.panaderia.excepcion.ConflictoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.dto.request.FormulaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.FormulaResponse;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.FormulaMapper;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FormulaService {

    private final FormulaRepository formulaRepository;
    private final ProductoRepository productoRepository;
    private final FormulaMapper formulaMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final FormulaVersionService versionService;

    @Transactional
    public FormulaResponse crear(FormulaRequest request) throws JsonProcessingException {

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));
        ReglasProducto.exigirElaborado(producto);

        if (formulaRepository.findByProductoId(
                request.getProductoId()
        ).isPresent()) {

            throw new ConflictoException("El producto ya tiene una fórmula");
        }

        Formula formula = formulaMapper.toEntity(
                request,
                producto
        );

        formula = formulaRepository.save(formula);
        versionService.registrar(formula);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(), "se ha creado una nueva formula",objectMapper.writeValueAsString(formulaMapper.toResponse(formula)));
        return formulaMapper.toResponse(formula);
    }

    @Transactional(readOnly = true)
    public List<FormulaResponse> listar() {

        return formulaRepository.findAll()
                .stream()
                .map(formulaMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public FormulaResponse buscarPorId(Integer id) {

        Formula formula = formulaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La fórmula no existe"));

        return formulaMapper.toResponse(formula);
    }

    @Transactional(readOnly = true)
    public FormulaResponse buscarPorProducto(
            Integer productoId
    ) {

        Formula formula = formulaRepository
                .findByProductoId(productoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto no tiene una fórmula"));

        return formulaMapper.toResponse(formula);
    }

    @Transactional
    public FormulaResponse actualizar(
            Integer id,
            FormulaRequest request
    ) throws JsonProcessingException {

        Formula formula = formulaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La fórmula no existe"));

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));
        ReglasProducto.exigirElaborado(producto);

        Integer formulaId = formula.getId();
        if (formulaRepository.findByProductoId(producto.getId())
                .filter(otra -> !otra.getId().equals(formulaId))
                .isPresent()) {
            throw new ConflictoException("El producto ya tiene una fórmula");
        }

        formulaMapper.updateEntity(
                formula,
                request,
                producto
        );

        formula = formulaRepository.save(formula);
        versionService.registrar(formula);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(), "se ha modificado una formula",objectMapper.writeValueAsString(formulaMapper.toResponse(formula)));
        return formulaMapper.toResponse(formula);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        Formula formula = formulaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La fórmula no existe"));
        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(), "se ha eliminado una formula",objectMapper.writeValueAsString(formulaMapper.toResponse(formula)));
        formulaRepository.delete(formula);
    }
}

