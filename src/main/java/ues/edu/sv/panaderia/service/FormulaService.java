package ues.edu.sv.panaderia.service;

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

    @Transactional
    public FormulaResponse crear(FormulaRequest request) throws JsonProcessingException {

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() -> new RuntimeException(
                "El producto no existe"
        ));

        if (formulaRepository.findByProductoId(
                request.getProductoId()
        ).isPresent()) {

            throw new RuntimeException(
                    "El producto ya tiene una fórmula"
            );
        }

        Formula formula = formulaMapper.toEntity(
                request,
                producto
        );

        formula = formulaRepository.save(formula);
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
                .orElseThrow(() -> new RuntimeException(
                        "La fórmula no existe"
                ));

        return formulaMapper.toResponse(formula);
    }

    @Transactional(readOnly = true)
    public FormulaResponse buscarPorProducto(
            Integer productoId
    ) {

        Formula formula = formulaRepository
                .findByProductoId(productoId)
                .orElseThrow(() -> new RuntimeException(
                        "El producto no tiene una fórmula"
                ));

        return formulaMapper.toResponse(formula);
    }

    @Transactional
    public FormulaResponse actualizar(
            Integer id,
            FormulaRequest request
    ) throws JsonProcessingException {

        Formula formula = formulaRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "La fórmula no existe"
                ));

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() -> new RuntimeException(
                "El producto no existe"
        ));

        formulaMapper.updateEntity(
                formula,
                request,
                producto
        );

        formula = formulaRepository.save(formula);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(), "se ha modificado una formula",objectMapper.writeValueAsString(formulaMapper.toResponse(formula)));
        return formulaMapper.toResponse(formula);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        Formula formula = formulaRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "La fórmula no existe"
                ));
        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(), "se ha eliminado una formula",objectMapper.writeValueAsString(formulaMapper.toResponse(formula)));
        formulaRepository.delete(formula);
    }
}

