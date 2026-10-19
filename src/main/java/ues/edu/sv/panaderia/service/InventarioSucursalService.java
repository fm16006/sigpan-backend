package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.response.SucursalResumenResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.InventarioMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * HU-61: punto unico para saber en que sucursal se opera y para obtener el inventario de un articulo
 * en esa sucursal.
 *
 * <p>Politica de apertura de inventarios: un articulo nuevo abre su inventario (en cero) en todas las
 * sucursales activas; una sucursal creada despues (o reactivada) lo abre bajo demanda, ya sea al
 * consultar sus existencias ({@link #completar}) o al primer movimiento ({@link #materiaEn},
 * {@link #productoEn}). Una fila ausente equivale a existencia cero.
 */
@Service
@RequiredArgsConstructor
public class InventarioSucursalService {

    private final SucursalRepository sucursalRepository;
    private final UsuarioRepository usuarioRepository;
    private final InventarioMateriaPrimaRepository inventarioMateriaPrimaRepository;
    private final InventarioProductoRepository inventarioProductoRepository;

    /** Id del usuario de la sesion, o null si la peticion es anonima (catalogo publico). */
    public static Integer usuarioDe(Jwt jwt) {

        return jwt == null ? null : Integer.valueOf(jwt.getSubject());
    }

    /** Sucursal que atiende la tienda en linea y las consultas sin sucursal: la activa mas antigua. */
    @Transactional(readOnly = true)
    public Sucursal sucursalEnLinea() {

        return sucursalRepository.findFirstByActivoTrueOrderByIdAsc()
                .orElseThrow(() -> new SolicitudInvalidaException("No hay una sucursal activa."));
    }

    @Transactional(readOnly = true)
    public Sucursal sucursal(Integer id) {

        return sucursalRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La sucursal no existe."));
    }

    /**
     * Sucursal en la que opera una peticion del personal: la pedida; si no, la del usuario;
     * si el usuario no tiene (o es anonimo), la principal.
     */
    @Transactional(readOnly = true)
    public Sucursal sucursalDe(Integer sucursalId, Integer usuarioId) {

        if (sucursalId != null) {
            return sucursal(sucursalId);
        }
        if (usuarioId != null) {
            Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
            if (usuario != null && usuario.getSucursal() != null) {
                return usuario.getSucursal();
            }
        }
        return sucursalEnLinea();
    }

    /**
     * Alcance de una consulta de existencias o movimientos: null si se pide el total de todas las
     * sucursales ({@code todas}); si no, la sucursal pedida o, por defecto, la del usuario.
     */
    @Transactional(readOnly = true)
    public Integer alcance(Integer sucursalId, boolean todas, Integer usuarioId) {

        return todas ? null : sucursalDe(sucursalId, usuarioId).getId();
    }

    /**
     * Alcance de una consulta de existencias del catalogo: null para la suma de todas ({@code todas});
     * la sucursal pedida; o, por defecto, la que atiende la tienda en linea.
     */
    @Transactional(readOnly = true)
    public Integer alcanceCatalogo(Integer sucursalId, boolean todas) {

        if (todas) {
            return null;
        }
        return sucursalId != null ? sucursal(sucursalId).getId() : sucursalEnLinea().getId();
    }

    /** Todas las sucursales por nombre, para elegirlas en las pantallas de inventario (activas o no). */
    @Transactional(readOnly = true)
    public List<SucursalResumenResponse> listarResumen() {

        return sucursalRepository.findAllByOrderByNombreAsc().stream()
                .map(s -> SucursalResumenResponse.builder()
                        .id(s.getId()).nombre(s.getNombre()).codigo(s.getCodigo()).activo(s.getActivo()).build())
                .toList();
    }

    /** Valida que una sucursal exista y devuelve su id; null se queda null (significa "todas"). */
    @Transactional(readOnly = true)
    public Integer validarSucursal(Integer sucursalId) {

        return sucursalId == null ? null : sucursal(sucursalId).getId();
    }

    /** Inventario de la materia prima en la sucursal; lo abre en cero si todavia no existe. */
    @Transactional
    public InventarioMateriaPrima materiaEn(MateriaPrima materia, Sucursal sucursal) {

        return inventarioMateriaPrimaRepository
                .findByMateriaPrimaIdAndSucursalId(materia.getId(), sucursal.getId())
                .orElseGet(() -> {
                    inventarioMateriaPrimaRepository.abrir(materia.getId(), sucursal.getId());
                    return inventarioMateriaPrimaRepository
                            .findByMateriaPrimaIdAndSucursalId(materia.getId(), sucursal.getId())
                            .orElseThrow(() -> new SolicitudInvalidaException(
                                    "No se pudo abrir el inventario de " + materia.getNombre()));
                });
    }

    /** Inventario del producto en la sucursal; lo abre en cero si todavia no existe. */
    @Transactional
    public InventarioProducto productoEn(Producto producto, Sucursal sucursal) {

        return inventarioProductoRepository
                .findByProductoIdAndSucursalId(producto.getId(), sucursal.getId())
                .orElseGet(() -> {
                    inventarioProductoRepository.abrir(producto.getId(), sucursal.getId());
                    return inventarioProductoRepository
                            .findByProductoIdAndSucursalId(producto.getId(), sucursal.getId())
                            .orElseThrow(() -> new SolicitudInvalidaException(
                                    "No se pudo abrir el inventario de " + producto.getNombre()));
                });
    }

    /** Existencia de una materia prima en la sucursal (cero si no tiene inventario ahi). */
    @Transactional(readOnly = true)
    public BigDecimal existenciaMateria(Integer materiaPrimaId, Integer sucursalId) {

        return inventarioMateriaPrimaRepository.findByMateriaPrimaIdAndSucursalId(materiaPrimaId, sucursalId)
                .map(InventarioMateriaPrima::getCantidad)
                .orElse(BigDecimal.ZERO);
    }

    /** Existencia de un producto en la sucursal (cero si no tiene inventario ahi). */
    @Transactional(readOnly = true)
    public BigDecimal existenciaProducto(Integer productoId, Integer sucursalId) {

        return inventarioProductoRepository.findByProductoIdAndSucursalId(productoId, sucursalId)
                .map(InventarioProducto::getCantidad)
                .orElse(BigDecimal.ZERO);
    }

    /** Existencia por materia prima: de una sucursal, o la suma de todas si {@code sucursalId} es null. */
    @Transactional(readOnly = true)
    public Map<Integer, BigDecimal> existenciasMaterias(Integer sucursalId) {

        Map<Integer, BigDecimal> existencias = new HashMap<>();
        var filas = sucursalId == null
                ? inventarioMateriaPrimaRepository.findAll()
                : inventarioMateriaPrimaRepository.findBySucursalId(sucursalId);
        filas.forEach(fila -> existencias.merge(fila.getMateriaPrima().getId(), fila.getCantidad(), BigDecimal::add));
        return existencias;
    }

    /** Existencia por producto: de una sucursal, o la suma de todas si {@code sucursalId} es null. */
    @Transactional(readOnly = true)
    public Map<Integer, BigDecimal> existenciasProductos(Integer sucursalId) {

        Map<Integer, BigDecimal> existencias = new HashMap<>();
        var filas = sucursalId == null
                ? inventarioProductoRepository.findAll()
                : inventarioProductoRepository.findBySucursalId(sucursalId);
        filas.forEach(fila -> existencias.merge(fila.getProducto().getId(), fila.getCantidad(), BigDecimal::add));
        return existencias;
    }

    /** Un articulo nuevo abre su inventario en todas las sucursales activas. */
    @Transactional
    public void abrirInventarios(MateriaPrima materia) {

        sucursalRepository.findAllByOrderByNombreAsc().stream()
                .filter(s -> Boolean.TRUE.equals(s.getActivo()))
                .forEach(s -> inventarioMateriaPrimaRepository.abrir(materia.getId(), s.getId()));
    }

    /** Un articulo nuevo abre su inventario en todas las sucursales activas. */
    @Transactional
    public void abrirInventarios(Producto producto) {

        sucursalRepository.findAllByOrderByNombreAsc().stream()
                .filter(s -> Boolean.TRUE.equals(s.getActivo()))
                .forEach(s -> inventarioProductoRepository.abrir(producto.getId(), s.getId()));
    }

    /** Abre, en cero, lo que a la sucursal le falte: sucursales creadas despues de los articulos. */
    @Transactional
    public void completar(Integer sucursalId) {

        if (sucursalId == null) {
            return;
        }
        inventarioMateriaPrimaRepository.abrirTodas(sucursalId);
        inventarioProductoRepository.abrirTodos(sucursalId);
    }
}
