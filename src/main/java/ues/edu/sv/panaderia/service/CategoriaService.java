package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.dto.request.CategoriaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CategoriaResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.mapper.CategoriaMapper;
import ues.edu.sv.panaderia.repository.CategoriaRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;
    private final CategoriaMapper categoriaMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;

    @Transactional
    public CategoriaResponse crear(CategoriaRequest request) throws JsonProcessingException {

        Categoria categoria = categoriaMapper.toEntity(request);

        categoria = categoriaRepository.save(categoria);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(), "se creo una nueva categoria", objectMapper.writeValueAsString(categoriaMapper.toResponse(categoria)));
        return categoriaMapper.toResponse(categoria);
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listar() {

        return categoriaRepository.findAll()
                .stream()
                .map(categoriaMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoriaResponse buscarPorId(Integer id) {

        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "La categoría no existe"
                ));

        return categoriaMapper.toResponse(categoria);
    }

    @Transactional
    public CategoriaResponse actualizar(
            Integer id,
            CategoriaRequest request
    ) throws JsonProcessingException {

        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "La categoría no existe"
                ));

        categoriaMapper.updateEntity(categoria, request);

        categoria = categoriaRepository.save(categoria);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(), "se actualizo una categoria", objectMapper.writeValueAsString(categoriaMapper.toResponse(categoria)));
        return categoriaMapper.toResponse(categoria);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "La categoría no existe"
                ));
        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(), "se elimino una categoria", objectMapper.writeValueAsString(categoriaMapper.toResponse(categoria)));
        categoriaRepository.delete(categoria);
    }
}

