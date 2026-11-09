package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.config.SeguridadConfig;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cantidades fuera de rango: dos lineas de 2147483647 desbordaban Integer::sum y daban total -0,50 en una cotizacion
 * sin sesion y un pedido de -50,00 persistido. Ahora la cantidad lleva @Min(1) y @Max(9999) y la suma por producto
 * tambien tiene tope: 422 con el cuerpo uniforme del manejador.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CantidadVentaIntegracionTest {

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private ProductoRepository productoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RolRepository rolRepository;

    private static String canasta(String... lineas) {
        return "{\"lineas\":[" + String.join(",", lineas) + "]}";
    }

    private static String linea(int productoId, long cantidad) {
        return "{\"productoId\":" + productoId + ",\"cantidad\":" + cantidad + "}";
    }

    private Producto pan() {
        Categoria categoria = categoriaRepository.save(Categoria.builder().nombre("Cantidad IT").build());
        return productoRepository.save(Producto.builder().codigo("it-cant").nombre("Pan cantidad").categoria(categoria)
                .precio(new BigDecimal("0.50")).stockMinimo(0).unidadVenta("unidad").especialidad(Especialidad.PAN_DULCE).build());
    }

    @Test
    @DisplayName("Cotizar con la cantidad en el tope (9999) sigue respondiendo 200 y el total exacto")
    void cantidadEnElTope() throws Exception {
        Producto pan = pan();

        mvc.perform(post("/ventas/cotizar").contentType(MediaType.APPLICATION_JSON).content(canasta(linea(pan.getId(), 9999))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4999.50));
    }

    @Test
    @DisplayName("Cantidad 0, negativa o mayor que 9999: 422 VALIDATION con el mensaje por campo")
    void cantidadFueraDeRango() throws Exception {
        Producto pan = pan();

        for (long cantidad : new long[]{0, -1, 10_000, 2_147_483_647L}) {
            mvc.perform(post("/ventas/cotizar").contentType(MediaType.APPLICATION_JSON).content(canasta(linea(pan.getId(), cantidad))))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("VALIDATION"))
                    .andExpect(jsonPath("$.errors['lineas[0].cantidad']").exists());
        }
    }

    @Test
    @DisplayName("Defecto 3: dos lineas de 2147483647 ya no desbordan la suma ni dan un total negativo (422)")
    void desbordeDeDosLineas() throws Exception {
        Producto pan = pan();

        mvc.perform(post("/ventas/cotizar").contentType(MediaType.APPLICATION_JSON)
                        .content(canasta(linea(pan.getId(), 2_147_483_647L), linea(pan.getId(), 2_147_483_647L))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION"));
    }

    @Test
    @DisplayName("Lineas validas del mismo producto que juntas pasan de 9999: 422 con error en 'cantidad'")
    void sumaPorProductoConTope() throws Exception {
        Producto pan = pan();

        mvc.perform(post("/ventas/cotizar").contentType(MediaType.APPLICATION_JSON)
                        .content(canasta(linea(pan.getId(), 9999), linea(pan.getId(), 1))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION"))
                .andExpect(jsonPath("$.message").value("Revisa los datos ingresados."))
                .andExpect(jsonPath("$.errors.cantidad").exists());
    }

    @Test
    @DisplayName("Un pedido con cantidad desorbitada se rechaza (422) y no crea venta alguna")
    void pedidoConCantidadDesorbitadaNoCreaNada() throws Exception {
        Producto pan = pan();
        Usuario cliente = usuarioRepository.save(Usuario.builder().nombre("Cliente cantidad").email("cantidad-it@sigpan.test")
                .password("x").rol(rolRepository.findByNombre("CLIENTE").orElseThrow()).build());

        mvc.perform(post("/ventas/pedido").contentType(MediaType.APPLICATION_JSON)
                        .content(canasta(linea(pan.getId(), 2_147_483_647L), linea(pan.getId(), 2_147_483_647L)))
                        .with(jwt().jwt(t -> t.subject(String.valueOf(cliente.getId())).claim(SeguridadConfig.CLAIM_ROL, "CLIENTE"))
                                .authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION"));

        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM ventas WHERE usuario_id = ?", Integer.class, cliente.getId()));
    }
}
