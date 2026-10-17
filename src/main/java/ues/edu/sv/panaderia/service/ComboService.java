package ues.edu.sv.panaderia.service;

import java.math.BigDecimal;

import ues.edu.sv.panaderia.repository.ComboDetalleRepository;

import ues.edu.sv.panaderia.modelo.entity.ComboDetalle;

import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.dto.request.ComboRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ComboResponse;
import ues.edu.sv.panaderia.modelo.entity.Combo;
import ues.edu.sv.panaderia.modelo.mapper.ComboMapper;
import ues.edu.sv.panaderia.repository.ComboRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ComboService {

    private final ComboRepository comboRepository;
    private final ComboMapper comboMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final ComboDetalleRepository comboDetalleRepository;

    @Transactional
    public ComboResponse crear(ComboRequest request) throws JsonProcessingException {

        Combo combo = comboMapper.toEntity(request);

        combo = comboRepository.save(combo);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(),
                "se ha creado un nuevo compo",
                objectMapper.writeValueAsString(comboMapper.toResponse(combo)));
        return comboMapper.toResponse(combo);
    }

    @Transactional(readOnly = true)
    public List<ComboResponse> listar() {

        return comboRepository.findAll()
                .stream()
                .map(comboMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ComboResponse> listarActivos() {

        return comboRepository.findByActivoTrue()
                .stream()
                .map(comboMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ComboResponse buscarPorId(Integer id) {

        Combo combo = comboRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El combo no existe"));

        return comboMapper.toResponse(combo);
    }

    @Transactional
    public ComboResponse actualizar(
            Integer id,
            ComboRequest request
    ) throws JsonProcessingException {

        Combo combo = comboRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El combo no existe"));

        comboMapper.updateEntity(combo, request);
        validarPrecio(combo);

        combo = comboRepository.save(combo);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se ha actualizado un  compo",
                objectMapper.writeValueAsString(comboMapper.toResponse(combo)));
        return comboMapper.toResponse(combo);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        Combo combo = comboRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El combo no existe"));

        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(),
                "se ha eliminado un compo",
                objectMapper.writeValueAsString(comboMapper.toResponse(combo)));
        comboRepository.delete(combo);
    }

    void validarPrecio(Combo combo) {

        List<ComboDetalle> detalles = comboDetalleRepository.findByComboId(combo.getId());
        if (detalles.isEmpty()) {
            return;
        }

        BigDecimal suma = detalles.stream()
                .map(d -> d.getProducto().getPrecio().multiply(BigDecimal.valueOf(d.getCantidad())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (combo.getPrecio().compareTo(suma) >= 0) {
            throw new SolicitudInvalidaException("El precio del combo ($" + combo.getPrecio()
                    + ") debe ser menor que la suma de sus productos ($" + suma + ")");
        }
    }
}
