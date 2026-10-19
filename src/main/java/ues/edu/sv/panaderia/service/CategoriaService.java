package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.dto.request.CategoriaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CategoriaResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.mapper.CategoriaMapper;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.ComboRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Categorias de productos y combos. Una categoria nunca se borra: productos, combos y ventas
 * historicas la referencian, asi que "eliminar" la desactiva y se puede reactivar.
 */
@Service
@RequiredArgsConstructor
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;
    private final ProductoRepository productoRepository;
    private final ComboRepository comboRepository;
    private final CategoriaMapper categoriaMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;

    @Transactional
    public CategoriaResponse crear(CategoriaRequest request) throws JsonProcessingException {

        Categoria categoria = categoriaMapper.toEntity(request);
        validarNombreUnico(categoria.getNombre(), null);

        categoria = categoriaRepository.save(categoria);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(), "se creo una nueva categoria", objectMapper.writeValueAsString(categoriaMapper.toResponse(categoria)));
        return categoriaMapper.toResponse(categoria);
    }

    /** Todas las categorias por nombre, con cuantos productos y combos usa cada una. */
    @Transactional(readOnly = true)
    public List<CategoriaResponse> listar() {

        Map<Integer, int[]> usoProductos = conteos(productoRepository.contarPorCategoria());
        Map<Integer, int[]> usoCombos = conteos(comboRepository.contarPorCategoria());

        return categoriaRepository.findAllByOrderByNombreAsc()
                .stream()
                .map(categoria -> conUso(categoria, usoProductos, usoCombos))
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoriaResponse buscarPorId(Integer id) {

        Categoria categoria = buscar(id);

        return conUso(categoria,
                conteos(productoRepository.contarPorCategoria()),
                conteos(comboRepository.contarPorCategoria()));
    }

    @Transactional
    public CategoriaResponse actualizar(
            Integer id,
            CategoriaRequest request
    ) throws JsonProcessingException {

        Categoria categoria = buscar(id);
        CategoriaResponse anterior = categoriaMapper.toResponse(categoria);

        categoriaMapper.updateEntity(categoria, request);
        validarNombreUnico(categoria.getNombre(), id);

        categoria = categoriaRepository.save(categoria);
        logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se actualizo la categoria " + categoria.getNombre(),
                anterior, categoriaMapper.toResponse(categoria));
        return buscarPorId(id);
    }

    /** "Eliminar" desactiva la categoria: sus productos, combos y ventas historicas la conservan. */
    @Transactional
    public CategoriaResponse desactivar(Integer id) throws JsonProcessingException {

        return cambiarEstado(id, false, TipoEvento.ELIMINAR_INFORMACION, "se desactivo la categoria ");
    }

    @Transactional
    public CategoriaResponse activar(Integer id) throws JsonProcessingException {

        return cambiarEstado(id, true, TipoEvento.ACTUALIZACION_INFORMACION, "se reactivo la categoria ");
    }

    private CategoriaResponse cambiarEstado(Integer id, boolean activo, TipoEvento evento, String mensaje)
            throws JsonProcessingException {

        Categoria categoria = buscar(id);
        CategoriaResponse anterior = categoriaMapper.toResponse(categoria);

        if (!Boolean.valueOf(activo).equals(categoria.getActivo())) {
            categoria.setActivo(activo);
            categoria = categoriaRepository.save(categoria);
            logService.registrarCambio(evento.name(), mensaje + categoria.getNombre(),
                    anterior, categoriaMapper.toResponse(categoria));
        }
        return buscarPorId(id);
    }

    private Categoria buscar(Integer id) {

        return categoriaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La categoría no existe"));
    }

    private void validarNombreUnico(String nombre, Integer idActual) {

        boolean repetido = idActual == null
                ? categoriaRepository.existsByNombreIgnoreCase(nombre)
                : categoriaRepository.existsByNombreIgnoreCaseAndIdNot(nombre, idActual);
        if (repetido) {
            throw new ConflictoException("Ya existe una categoría con el nombre " + nombre);
        }
    }

    private CategoriaResponse conUso(Categoria categoria, Map<Integer, int[]> productos, Map<Integer, int[]> combos) {

        int[] p = productos.getOrDefault(categoria.getId(), new int[2]);
        int[] c = combos.getOrDefault(categoria.getId(), new int[2]);
        return categoriaMapper.toResponse(categoria, p[0], p[1], c[0], c[1]);
    }

    /** Filas [categoriaId, total, activos] a un mapa categoriaId -> [total, activos]. */
    private static Map<Integer, int[]> conteos(List<Object[]> filas) {

        Map<Integer, int[]> conteos = new HashMap<>();
        for (Object[] fila : filas) {
            conteos.put(((Number) fila[0]).intValue(),
                    new int[]{((Number) fila[1]).intValue(), fila[2] == null ? 0 : ((Number) fila[2]).intValue()});
        }
        return conteos;
    }
}
