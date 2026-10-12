package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.dto.request.PromocionRequest;
import ues.edu.sv.panaderia.modelo.dto.response.PromocionResponse;
import ues.edu.sv.panaderia.modelo.entity.Promocion;
import ues.edu.sv.panaderia.modelo.mapper.PromocionMapper;
import ues.edu.sv.panaderia.repository.PromocionRepository;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PromocionService {

    private final PromocionRepository promocionRepository;
    private final PromocionMapper promocionMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;

    @Transactional
    public PromocionResponse crear(
            PromocionRequest request
    ) throws JsonProcessingException {

        Promocion promocion =
                promocionMapper.toEntity(request);

        promocion =
                promocionRepository.save(promocion);

        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(), "se ha creado una nueva promocion",objectMapper.writeValueAsString(promocionMapper.toResponse(promocion)));
        return promocionMapper.toResponse(promocion);
    }

    @Transactional(readOnly = true)
    public List<PromocionResponse> listar() {

        return promocionRepository.findAll()
                .stream()
                .map(promocionMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PromocionResponse> listarActivas() {

        return promocionRepository.findByActivoTrue()
                .stream()
                .map(promocionMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PromocionResponse> listarVigentes() {

        LocalDate hoy = LocalDate.now();

        return promocionRepository
                .findByFechaInicioLessThanEqualAndFechaFinGreaterThanEqualAndActivoTrue(
                        hoy,
                        hoy
                )
                .stream()
                .map(promocionMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PromocionResponse buscarPorId(
            Integer id
    ) {

        Promocion promocion =
                promocionRepository.findById(id)
                        .orElseThrow(() -> new RuntimeException(
                                "La promoción no existe"
                        ));

        return promocionMapper.toResponse(promocion);
    }

    @Transactional
    public PromocionResponse actualizar(
            Integer id,
            PromocionRequest request
    ) throws JsonProcessingException {

        Promocion promocion =
                promocionRepository.findById(id)
                        .orElseThrow(() -> new RuntimeException(
                                "La promoción no existe"
                        ));

        promocionMapper.updateEntity(
                promocion,
                request
        );

        promocion =
                promocionRepository.save(promocion);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(), "se ha actualizado una promocion",objectMapper.writeValueAsString(promocionMapper.toResponse(promocion)));
        return promocionMapper.toResponse(promocion);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        Promocion promocion =
                promocionRepository.findById(id)
                        .orElseThrow(() -> new RuntimeException(
                                "La promoción no existe"
                        ));

        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(), "se ha eliminado una promocion",objectMapper.writeValueAsString(promocionMapper.toResponse(promocion)));
        promocionRepository.delete(promocion);
    }
}

