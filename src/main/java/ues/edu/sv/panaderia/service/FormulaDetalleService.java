package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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

    @Transactional
    public FormulaDetalleResponse crear(
            FormulaDetalleRequest request
    ) {

        Formula formula = formulaRepository.findById(
                request.getFormulaId()
        ).orElseThrow(() -> new RuntimeException(
                "La fórmula no existe"
        ));

        MateriaPrima materiaPrima = materiaPrimaRepository.findById(
                request.getMateriaPrimaId()
        ).orElseThrow(() -> new RuntimeException(
                "La materia prima no existe"
        ));

        FormulaDetalle detalle = formulaDetalleMapper.toEntity(
                request,
                formula,
                materiaPrima
        );

        detalle = formulaDetalleRepository.save(detalle);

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
                .orElseThrow(() -> new RuntimeException(
                        "El detalle de fórmula no existe"
                ));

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
    ) {

        FormulaDetalle detalle =
                formulaDetalleRepository.findById(id)
                        .orElseThrow(() -> new RuntimeException(
                                "El detalle de fórmula no existe"
                        ));

        Formula formula = formulaRepository.findById(
                request.getFormulaId()
        ).orElseThrow(() -> new RuntimeException(
                "La fórmula no existe"
        ));

        MateriaPrima materiaPrima =
                materiaPrimaRepository.findById(
                        request.getMateriaPrimaId()
                ).orElseThrow(() -> new RuntimeException(
                        "La materia prima no existe"
                ));

        formulaDetalleMapper.updateEntity(
                detalle,
                request,
                formula,
                materiaPrima
        );

        detalle = formulaDetalleRepository.save(detalle);

        return formulaDetalleMapper.toResponse(detalle);
    }

    @Transactional
    public void eliminar(Integer id) {

        FormulaDetalle detalle =
                formulaDetalleRepository.findById(id)
                        .orElseThrow(() -> new RuntimeException(
                                "El detalle de fórmula no existe"
                        ));

        formulaDetalleRepository.delete(detalle);
    }
}

