package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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

    @Transactional
    public PromocionResponse crear(
            PromocionRequest request
    ) {

        Promocion promocion =
                promocionMapper.toEntity(request);

        promocion =
                promocionRepository.save(promocion);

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
    ) {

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

        return promocionMapper.toResponse(promocion);
    }

    @Transactional
    public void eliminar(Integer id) {

        Promocion promocion =
                promocionRepository.findById(id)
                        .orElseThrow(() -> new RuntimeException(
                                "La promoción no existe"
                        ));

        promocionRepository.delete(promocion);
    }
}

