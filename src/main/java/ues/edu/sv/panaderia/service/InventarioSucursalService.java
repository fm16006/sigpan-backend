package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.repository.InventarioMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.SucursalRepository;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * La panaderia opera en una sola sucursal (la principal). El modelo de datos conserva la entidad
 * sucursal para una expansion futura, asi que ventas, inventarios, movimientos, producciones y compras
 * siguen guardando la sucursal: siempre la principal, que se resuelve aqui.
 *
 * <p>Un articulo nuevo abre su inventario (en cero) en la principal; si por alguna razon falta, se abre
 * bajo demanda al consultar las existencias ({@link #completar}) o al primer movimiento
 * ({@link #materiaEn}, {@link #productoEn}). Una fila ausente equivale a existencia cero.
 */
@Service
@RequiredArgsConstructor
public class InventarioSucursalService {

    private final SucursalRepository sucursalRepository;
    private final InventarioMateriaPrimaRepository inventarioMateriaPrimaRepository;
    private final InventarioProductoRepository inventarioProductoRepository;

    /** Id del usuario de la sesion, o null si la peticion es anonima (catalogo publico). */
    public static Integer usuarioDe(Jwt jwt) {

        return jwt == null ? null : Integer.valueOf(jwt.getSubject());
    }

    /** La sucursal en la que opera todo el negocio: la activa mas antigua (Principal). */
    @Transactional(readOnly = true)
    public Sucursal principal() {

        return sucursalRepository.findFirstByActivoTrueOrderByIdAsc()
                .orElseThrow(() -> new SolicitudInvalidaException("No hay una sucursal activa."));
    }

    /** Inventario de la materia prima; lo abre en cero si todavia no existe. */
    @Transactional
    public InventarioMateriaPrima materiaEn(MateriaPrima materia) {

        Integer sucursalId = principal().getId();
        return inventarioMateriaPrimaRepository
                .findByMateriaPrimaIdAndSucursalId(materia.getId(), sucursalId)
                .orElseGet(() -> {
                    inventarioMateriaPrimaRepository.abrir(materia.getId(), sucursalId);
                    return inventarioMateriaPrimaRepository
                            .findByMateriaPrimaIdAndSucursalId(materia.getId(), sucursalId)
                            .orElseThrow(() -> new SolicitudInvalidaException(
                                    "No se pudo abrir el inventario de " + materia.getNombre()));
                });
    }

    /** Inventario del producto; lo abre en cero si todavia no existe. */
    @Transactional
    public InventarioProducto productoEn(Producto producto) {

        Integer sucursalId = principal().getId();
        return inventarioProductoRepository
                .findByProductoIdAndSucursalId(producto.getId(), sucursalId)
                .orElseGet(() -> {
                    inventarioProductoRepository.abrir(producto.getId(), sucursalId);
                    return inventarioProductoRepository
                            .findByProductoIdAndSucursalId(producto.getId(), sucursalId)
                            .orElseThrow(() -> new SolicitudInvalidaException(
                                    "No se pudo abrir el inventario de " + producto.getNombre()));
                });
    }

    /** Existencia de una materia prima (cero si no tiene inventario). */
    @Transactional(readOnly = true)
    public BigDecimal existenciaMateria(Integer materiaPrimaId) {

        return inventarioMateriaPrimaRepository.findByMateriaPrimaIdAndSucursalId(materiaPrimaId, principal().getId())
                .map(InventarioMateriaPrima::getCantidad)
                .orElse(BigDecimal.ZERO);
    }

    /** Existencia de un producto (cero si no tiene inventario). */
    @Transactional(readOnly = true)
    public BigDecimal existenciaProducto(Integer productoId) {

        return inventarioProductoRepository.findByProductoIdAndSucursalId(productoId, principal().getId())
                .map(InventarioProducto::getCantidad)
                .orElse(BigDecimal.ZERO);
    }

    /** Existencia por materia prima. */
    @Transactional(readOnly = true)
    public Map<Integer, BigDecimal> existenciasMaterias() {

        Map<Integer, BigDecimal> existencias = new HashMap<>();
        inventarioMateriaPrimaRepository.findBySucursalId(principal().getId())
                .forEach(fila -> existencias.put(fila.getMateriaPrima().getId(), fila.getCantidad()));
        return existencias;
    }

    /** Existencia por producto. */
    @Transactional(readOnly = true)
    public Map<Integer, BigDecimal> existenciasProductos() {

        Map<Integer, BigDecimal> existencias = new HashMap<>();
        inventarioProductoRepository.findBySucursalId(principal().getId())
                .forEach(fila -> existencias.put(fila.getProducto().getId(), fila.getCantidad()));
        return existencias;
    }

    /** Un articulo nuevo abre su inventario, en cero. */
    @Transactional
    public void abrirInventarios(MateriaPrima materia) {

        inventarioMateriaPrimaRepository.abrir(materia.getId(), principal().getId());
    }

    /** Un articulo nuevo abre su inventario, en cero. */
    @Transactional
    public void abrirInventarios(Producto producto) {

        inventarioProductoRepository.abrir(producto.getId(), principal().getId());
    }

    /** Abre, en cero, el inventario de los articulos que todavia no lo tienen; devuelve la sucursal. */
    @Transactional
    public Integer completar() {

        Integer sucursalId = principal().getId();
        inventarioMateriaPrimaRepository.abrirTodas(sucursalId);
        inventarioProductoRepository.abrirTodos(sucursalId);
        return sucursalId;
    }
}
