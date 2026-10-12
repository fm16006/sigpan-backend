package ues.edu.sv.panaderia.service;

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
                .orElseThrow(() -> new RuntimeException(
                        "El combo no existe"
                ));

        return comboMapper.toResponse(combo);
    }

    @Transactional
    public ComboResponse actualizar(
            Integer id,
            ComboRequest request
    ) throws JsonProcessingException {

        Combo combo = comboRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "El combo no existe"
                ));

        comboMapper.updateEntity(combo, request);

        combo = comboRepository.save(combo);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se ha actualizado un  compo",
                objectMapper.writeValueAsString(comboMapper.toResponse(combo)));
        return comboMapper.toResponse(combo);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        Combo combo = comboRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "El combo no existe"
                ));

        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(),
                "se ha eliminado un compo",
                objectMapper.writeValueAsString(comboMapper.toResponse(combo)));
        comboRepository.delete(combo);
    }
}
