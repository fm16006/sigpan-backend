package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.AlcancePromocion;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.ValidacionCamposException;
import ues.edu.sv.panaderia.modelo.dto.request.PromocionRequest;
import ues.edu.sv.panaderia.modelo.dto.response.PromocionResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Promocion;
import ues.edu.sv.panaderia.modelo.entity.PromocionCategoria;
import ues.edu.sv.panaderia.modelo.entity.PromocionProducto;
import ues.edu.sv.panaderia.modelo.mapper.PromocionMapper;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.PromocionCategoriaRepository;
import ues.edu.sv.panaderia.repository.PromocionProductoRepository;
import ues.edu.sv.panaderia.repository.PromocionRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PromocionService {

    private final PromocionRepository promocionRepository;
    private final PromocionProductoRepository promocionProductoRepository;
    private final PromocionCategoriaRepository promocionCategoriaRepository;
    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final PromocionMapper promocionMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final Clock reloj;

    @Transactional
    public PromocionResponse crear(
            PromocionRequest request
    ) throws JsonProcessingException {

        AlcanceResuelto alcance = resolverAlcance(request, Set.of(), Set.of());

        Promocion promocion =
                promocionMapper.toEntity(request);

        promocion =
                promocionRepository.save(promocion);

        if (alcance != null) {
            aplicarAlcance(promocion, alcance);
        }

        PromocionResponse respuesta = responder(promocion);
        logService.registrarCambio(TipoEvento.REGISTRO_INFORMACION.name(), "se ha creado una nueva promocion",
                null, paraBitacora(respuesta));
        return respuesta;
    }

    @Transactional(readOnly = true)
    public List<PromocionResponse> listar() {

        return responder(promocionRepository.findAll());
    }

    @Transactional(readOnly = true)
    public List<PromocionResponse> listarActivas() {

        return responder(promocionRepository.findByActivoTrue());
    }

    @Transactional(readOnly = true)
    public List<PromocionResponse> listarVigentes() {

        LocalDate hoy = LocalDate.now(reloj);

        return responder(promocionRepository
                .findByFechaInicioLessThanEqualAndFechaFinGreaterThanEqualAndActivoTrue(
                        hoy,
                        hoy
                ));
    }

    @Transactional(readOnly = true)
    public PromocionResponse buscarPorId(
            Integer id
    ) {

        return responder(buscar(id));
    }

    @Transactional
    public PromocionResponse actualizar(
            Integer id,
            PromocionRequest request
    ) throws JsonProcessingException {

        Promocion promocion = buscar(id);

        PromocionResponse anterior = responder(promocion);
        AlcanceResuelto alcance = resolverAlcance(request,
                Set.copyOf(anterior.getProductoIds()), Set.copyOf(anterior.getCategoriaIds()));

        promocionMapper.updateEntity(
                promocion,
                request
        );

        promocion =
                promocionRepository.save(promocion);

        if (alcance != null) {
            aplicarAlcance(promocion, alcance);
        }

        PromocionResponse respuesta = responder(promocion);
        logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(), "se ha actualizado una promocion",
                paraBitacora(anterior), paraBitacora(respuesta));
        return respuesta;
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        Promocion promocion = buscar(id);

        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(), "se ha eliminado una promocion",
                objectMapper.writeValueAsString(paraBitacora(responder(promocion))));
        promocionProductoRepository.deleteAll(promocionProductoRepository.findByPromocionId(id));
        promocionCategoriaRepository.deleteAll(promocionCategoriaRepository.findByIdPromocionId(id));
        promocionRepository.delete(promocion);
    }

    // ------------------------------------------------------------------
    // Alcance (HU-64)
    // ------------------------------------------------------------------

    /** Alcance ya validado: los conjuntos vacios dejan limpia la relacion que no corresponde. */
    private record AlcanceResuelto(AlcancePromocion alcance, Set<Integer> productoIds, Set<Integer> categoriaIds) {
    }

    /**
     * Valida el alcance pedido. Devuelve null cuando el request no trae alcance (clientes anteriores a la HU-64):
     * en ese caso no se toca nada. Con TODOS se ignoran productos y categorias; con CATEGORIAS, los productos;
     * con PRODUCTOS, las categorias. Lo que ya estaba vinculado (aunque se haya desactivado despues) se tolera,
     * pero el alcance necesita al menos un elemento activo y no se pueden agregar elementos inactivos.
     */
    private AlcanceResuelto resolverAlcance(PromocionRequest request, Set<Integer> productosActuales,
                                            Set<Integer> categoriasActuales) {

        if (request.getAlcance() == null || request.getAlcance().isBlank()) {
            return null;
        }
        AlcancePromocion alcance = AlcancePromocion.valueOf(request.getAlcance());

        return switch (alcance) {
            case TODOS -> new AlcanceResuelto(alcance, Set.of(), Set.of());
            case CATEGORIAS -> new AlcanceResuelto(alcance, Set.of(),
                    validarCategorias(request.getCategoriaIds(), categoriasActuales));
            case PRODUCTOS -> new AlcanceResuelto(alcance,
                    validarProductos(request.getProductoIds(), productosActuales), Set.of());
        };
    }

    private Set<Integer> validarProductos(List<Integer> pedidos, Set<Integer> actuales) {

        Set<Integer> ids = sinRepetidos(pedidos);
        if (ids.isEmpty()) {
            throw error("productoIds", "Elegí al menos un producto activo para la promoción.");
        }
        Map<Integer, Producto> encontrados = productoRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Producto::getId, p -> p));

        boolean hayActivo = false;
        for (Integer id : ids) {
            Producto producto = encontrados.get(id);
            if (producto == null) {
                throw error("productoIds", "El producto " + id + " no existe.");
            }
            if (Boolean.TRUE.equals(producto.getActivo())) {
                hayActivo = true;
            } else if (!actuales.contains(id)) {
                throw error("productoIds", "El producto '" + producto.getNombre()
                        + "' está desactivado y no se puede agregar a la promoción.");
            }
        }
        if (!hayActivo) {
            throw error("productoIds", "Elegí al menos un producto activo para la promoción.");
        }
        return ids;
    }

    private Set<Integer> validarCategorias(List<Integer> pedidas, Set<Integer> actuales) {

        Set<Integer> ids = sinRepetidos(pedidas);
        if (ids.isEmpty()) {
            throw error("categoriaIds", "Elegí al menos una categoría activa para la promoción.");
        }
        Map<Integer, Categoria> encontradas = categoriaRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Categoria::getId, c -> c));

        boolean hayActiva = false;
        for (Integer id : ids) {
            Categoria categoria = encontradas.get(id);
            if (categoria == null) {
                throw error("categoriaIds", "La categoría " + id + " no existe.");
            }
            if (Boolean.TRUE.equals(categoria.getActivo())) {
                hayActiva = true;
            } else if (!actuales.contains(id)) {
                throw error("categoriaIds", "La categoría '" + categoria.getNombre()
                        + "' está desactivada y no se puede agregar a la promoción.");
            }
        }
        if (!hayActiva) {
            throw error("categoriaIds", "Elegí al menos una categoría activa para la promoción.");
        }
        return ids;
    }

    private static Set<Integer> sinRepetidos(Collection<Integer> ids) {

        Set<Integer> resultado = new LinkedHashSet<>();
        if (ids != null) {
            ids.stream().filter(Objects::nonNull).forEach(resultado::add);
        }
        return resultado;
    }

    private static ValidacionCamposException error(String campo, String mensaje) {
        return new ValidacionCamposException(Map.of(campo, mensaje));
    }

    /** Deja en la base exactamente los productos y categorias del alcance: quita lo que sobra y agrega lo nuevo. */
    private void aplicarAlcance(Promocion promocion, AlcanceResuelto resuelto) {

        promocion.setAlcance(resuelto.alcance());
        promocionRepository.save(promocion);

        List<PromocionProducto> vinculos = promocionProductoRepository.findByPromocionId(promocion.getId());
        Set<Integer> productosActuales = vinculos.stream()
                .map(v -> v.getProducto().getId())
                .collect(Collectors.toSet());
        promocionProductoRepository.deleteAll(vinculos.stream()
                .filter(v -> !resuelto.productoIds().contains(v.getProducto().getId()))
                .toList());
        for (Integer productoId : resuelto.productoIds()) {
            if (!productosActuales.contains(productoId)) {
                promocionProductoRepository.save(PromocionProducto.builder()
                        .promocion(promocion)
                        .producto(productoRepository.getReferenceById(productoId))
                        .build());
            }
        }

        List<PromocionCategoria> categorias = promocionCategoriaRepository.findByIdPromocionId(promocion.getId());
        Set<Integer> categoriasActuales = categorias.stream()
                .map(PromocionCategoria::categoriaId)
                .collect(Collectors.toSet());
        promocionCategoriaRepository.deleteAll(categorias.stream()
                .filter(c -> !resuelto.categoriaIds().contains(c.categoriaId()))
                .toList());
        for (Integer categoriaId : resuelto.categoriaIds()) {
            if (!categoriasActuales.contains(categoriaId)) {
                promocionCategoriaRepository.save(PromocionCategoria.de(promocion.getId(), categoriaId));
            }
        }
        // Que las lecturas siguientes de esta transaccion (la respuesta y la bitacora) vean el estado final.
        promocionProductoRepository.flush();
        promocionCategoriaRepository.flush();
    }

    /**
     * Largo maximo del JSON de una promocion en la bitacora. La columna `valor` ya no tiene tope (V42, DEF-22);
     * se conserva para que el registro siga siendo legible cuando el alcance tiene muchos productos.
     */
    private static final int LARGO_MAXIMO_BITACORA = 900;

    /**
     * La promocion tal como se guarda en la bitacora: con su alcance, categorias y el total de productos. Si la
     * lista de ids de productos haria desbordar la columna, se omite y queda solo el total.
     */
    private Map<String, Object> paraBitacora(PromocionResponse respuesta) throws JsonProcessingException {

        Map<String, Object> datos = new LinkedHashMap<>(objectMapper.convertValue(respuesta,
                new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() { }));
        datos.put("totalProductos", respuesta.getProductoIds().size());
        if (objectMapper.writeValueAsString(datos).length() > LARGO_MAXIMO_BITACORA) {
            datos.remove("productoIds");
        }
        return datos;
    }

    // ------------------------------------------------------------------
    // Respuestas con el alcance resuelto
    // ------------------------------------------------------------------

    private Promocion buscar(Integer id) {

        return promocionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La promoción no existe"));
    }

    private PromocionResponse responder(Promocion promocion) {

        return responder(List.of(promocion)).get(0);
    }

    /** Arma las respuestas cargando productos y categorias de todas las promociones con una consulta por tabla. */
    private List<PromocionResponse> responder(List<Promocion> promociones) {

        if (promociones.isEmpty()) {
            return List.of();
        }
        List<Integer> ids = promociones.stream().map(Promocion::getId).toList();

        Map<Integer, Set<Integer>> productos = new HashMap<>();
        promocionProductoRepository.findByPromocionIdIn(ids).forEach(v ->
                productos.computeIfAbsent(v.getPromocion().getId(), k -> new TreeSet<>()).add(v.getProducto().getId()));

        Map<Integer, Set<Integer>> categorias = new HashMap<>();
        promocionCategoriaRepository.findByIdPromocionIdIn(ids).forEach(v ->
                categorias.computeIfAbsent(v.promocionId(), k -> new TreeSet<>()).add(v.categoriaId()));

        Set<Integer> todasLasCategorias = categorias.values().stream()
                .flatMap(Set::stream)
                .collect(Collectors.toSet());
        Map<Integer, String> nombres = new LinkedHashMap<>();
        categoriaRepository.findAllById(todasLasCategorias).stream()
                .sorted(Comparator.comparing(Categoria::getNombre, String.CASE_INSENSITIVE_ORDER))
                .forEach(c -> nombres.put(c.getId(), c.getNombre()));

        List<PromocionResponse> respuestas = new ArrayList<>();
        for (Promocion promocion : promociones) {
            Set<Integer> suyas = categorias.getOrDefault(promocion.getId(), Set.of());
            List<Integer> categoriaIds = nombres.keySet().stream().filter(suyas::contains).toList();
            respuestas.add(promocionMapper.toResponse(promocion,
                    List.copyOf(productos.getOrDefault(promocion.getId(), Set.of())),
                    categoriaIds,
                    categoriaIds.stream().map(nombres::get).toList()));
        }
        return respuestas;
    }
}
