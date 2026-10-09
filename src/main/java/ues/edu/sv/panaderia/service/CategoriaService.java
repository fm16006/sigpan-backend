package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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

    @Transactional
    public CategoriaResponse crear(CategoriaRequest request) {

        Categoria categoria = categoriaMapper.toEntity(request);

        categoria = categoriaRepository.save(categoria);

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
    ) {

        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "La categoría no existe"
                ));

        categoriaMapper.updateEntity(categoria, request);

        categoria = categoriaRepository.save(categoria);

        return categoriaMapper.toResponse(categoria);
    }

    @Transactional
    public void eliminar(Integer id) {

        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "La categoría no existe"
                ));

        categoriaRepository.delete(categoria);
    }
}

