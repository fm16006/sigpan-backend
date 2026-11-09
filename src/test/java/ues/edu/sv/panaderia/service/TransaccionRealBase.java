package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.config.SeguridadConfig;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/**
 * Base de las pruebas que necesitan transacciones confirmadas de verdad: concurrencia (peticiones HTTP simultaneas
 * desde hilos reales, una transaccion por peticion, compitiendo por las mismas filas) y rollback (comprobar contra la
 * base que no quedo nada). Por eso NO usan @Transactional: al terminar borran todo lo que dejaron (filas con id mayor
 * que el maximo que habia al empezar), con los disparadores de inmutabilidad desactivados solo dentro de esa limpieza
 * (SET LOCAL session_replication_role, que pide un usuario con privilegios: el de la CI y el de desarrollo lo son).
 * Surefire corre las clases en serie, asi que nada mas escribe en la base mientras tanto.
 */
@SpringBootTest
@AutoConfigureMockMvc
abstract class TransaccionRealBase {

    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected TransactionTemplate transaccion;
    @Autowired
    protected UsuarioRepository usuarioRepository;
    @Autowired
    protected RolRepository rolRepository;
    @Autowired
    protected CategoriaRepository categoriaRepository;
    @Autowired
    protected ProductoRepository productoRepository;
    @Autowired
    protected InventarioProductoRepository inventarioProductoRepository;
    @Autowired
    protected InventarioSucursalService inventarioSucursalService;

    private final Map<String, Long> marcaDeAgua = new HashMap<>();

    @BeforeEach
    void marcarBase() {
        marcaDeAgua.clear();
        for (String tabla : tablasConId()) {
            marcaDeAgua.put(tabla, jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM \"" + tabla + "\"", Long.class));
        }
    }

    @AfterEach
    void limpiarBase() {
        transaccion.executeWithoutResult(estado -> {
            jdbc.execute("SET LOCAL session_replication_role = replica");
            marcaDeAgua.forEach((tabla, id) -> jdbc.update("DELETE FROM \"" + tabla + "\" WHERE id > ?", id));
        });
    }

    private List<String> tablasConId() {
        return jdbc.queryForList("""
                SELECT c.table_name FROM information_schema.columns c
                JOIN information_schema.tables t ON t.table_schema = c.table_schema AND t.table_name = c.table_name
                WHERE c.table_schema = current_schema() AND t.table_type = 'BASE TABLE' AND c.column_name = 'id'
                  AND c.data_type IN ('integer', 'bigint', 'smallint') AND c.table_name <> 'flyway_schema_history'
                """, String.class);
    }

    /** Sufijo unico para que dos ejecuciones no choquen en correos o codigos. */
    protected static String unico() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    protected Usuario usuario(String rol) {
        return usuarioRepository.save(Usuario.builder().nombre(rol + " conc").email(rol.toLowerCase() + "-" + unico() + "@sigpan.test")
                .password("x").rol(rolRepository.findByNombre(rol).orElseThrow()).build());
    }

    /** Un producto de reventa a 0,50 con la existencia indicada en la sucursal principal. */
    protected Producto productoConExistencia(int unidades) {
        Categoria categoria = categoriaRepository.save(Categoria.builder().nombre("Conc " + unico()).build());
        Producto pan = productoRepository.save(Producto.builder().codigo("conc-" + unico()).nombre("Pan concurrente")
                .categoria(categoria).precio(new BigDecimal("0.50")).stockMinimo(0).unidadVenta("unidad")
                .especialidad(Especialidad.PAN_DULCE).build());
        InventarioProducto inventario = inventarioSucursalService.productoEn(pan);
        inventario.setCantidad(new BigDecimal(unidades));
        inventarioProductoRepository.save(inventario);
        return pan;
    }

    /** Sesion JWT de la peticion (la misma que arma el filtro de seguridad real). */
    protected static RequestPostProcessor sesion(Usuario usuario, String rol) {
        return jwt().jwt(t -> t.subject(String.valueOf(usuario.getId())).claim(SeguridadConfig.CLAIM_ROL, rol))
                .authorities(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    /**
     * Lanza {@code n} tareas a la vez: todas esperan en la misma compuerta y salen juntas. Devuelve los resultados
     * en orden; si una tarea falla con excepcion, la prueba falla con ella.
     */
    protected static <T> List<T> enParalelo(int n, IntFunction<Callable<T>> tarea) throws Exception {
        ExecutorService hilos = Executors.newFixedThreadPool(n);
        try {
            CountDownLatch listos = new CountDownLatch(n);
            CountDownLatch salida = new CountDownLatch(1);
            List<Future<T>> futuros = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                Callable<T> trabajo = tarea.apply(i);
                futuros.add(hilos.submit(() -> {
                    listos.countDown();
                    salida.await();
                    return trabajo.call();
                }));
            }
            listos.await(30, TimeUnit.SECONDS);
            salida.countDown();
            List<T> resultados = new ArrayList<>();
            for (Future<T> futuro : futuros) {
                resultados.add(futuro.get(60, TimeUnit.SECONDS));
            }
            return resultados;
        } finally {
            hilos.shutdownNow();
        }
    }
}
