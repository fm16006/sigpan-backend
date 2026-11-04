package ues.edu.sv.panaderia.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import ues.edu.sv.panaderia.modelo.dto.response.ErrorResponse;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SeguridadConfig {

    public static final String CLAIM_ROL = "rol";

    private static final String[] RUTAS_DOCUMENTACION = {
            "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**"
    };

    private static final String[] RUTAS_USUARIO_PUBLICAS = {
            "/usuarios/login", "/usuarios/login/google", "/usuarios/renovar-token", "/usuarios/logout",
            "/usuarios/reenviar-verificacion"
    };

    private static final String[] RUTAS_CATALOGO = {
            "/productos", "/productos/**", "/categorias", "/categorias/**",
            "/promociones", "/promociones/**", "/promociones-productos", "/promociones-productos/**",
            "/combos", "/combos/**", "/combos-detalles", "/combos-detalles/**",
            "/escalas-precio", "/escalas-precio/**"
    };

    private static final String[] RUTAS_INVENTARIO = {
            "/materias-primas", "/materias-primas/**", "/inventarios", "/inventarios/**",
            "/movimientos-inventario", "/movimientos-inventario/**", "/tomas-fisicas", "/tomas-fisicas/**"
    };

    private static final String[] RUTAS_COMPRAS = {
            "/proveedores", "/proveedores/**", "/compras", "/compras/**"
    };

    private static final String[] RUTAS_PRODUCCION = {
            "/formulas", "/formulas/**", "/formula-detalles", "/formula-detalles/**",
            "/producciones", "/producciones/**", "/produccion-detalle", "/produccion-detalle/**"
    };

    /**
     * Roles que pueden generar al menos un reporte. Es la primera barrera; cada reporte declara en su contrato
     * los roles que lo pueden generar y el servidor lo vuelve a verificar (403).
     */
    // Roles que ven al menos un reporte; cada reporte declara los suyos y el motor los verifica (403).
    private static final String[] ROLES_REPORTES = {Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION, Roles.BODEGUERO,
            Roles.DESPACHADOR, Roles.AUDITOR};

    private final SeguridadProperties propiedades;
    private final ObjectMapper objectMapper;

    @Bean
    public SecurityFilterChain cadenaSeguridad(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(origenesPermitidos()))
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(rutas -> rutas
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(RUTAS_DOCUMENTACION).permitAll()
                        .requestMatchers(HttpMethod.GET, "/").permitAll()
                        .requestMatchers("/error").permitAll()

                        .requestMatchers(HttpMethod.POST, "/usuarios").permitAll()
                        .requestMatchers(HttpMethod.GET, "/usuarios/verificar").permitAll()
                        .requestMatchers(HttpMethod.POST, RUTAS_USUARIO_PUBLICAS).permitAll()
                        .requestMatchers(HttpMethod.GET, "/usuarios/perfil").authenticated()
                        .requestMatchers("/mi-cuenta", "/mi-cuenta/**").authenticated()
                        .requestMatchers("/usuarios", "/usuarios/**", "/roles", "/roles/**")
                        .hasRole(Roles.ADMINISTRADOR)

                        .requestMatchers(HttpMethod.GET, "/combos/pos")
                        .hasAnyRole(Roles.ADMINISTRADOR, Roles.CAJERO)
                        // HU-06: la linea de tiempo dice quien cambio cada precio; no es parte del catalogo publico.
                        .requestMatchers(HttpMethod.GET, "/productos/*/precios")
                        .hasAnyRole(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION)
                        .requestMatchers(HttpMethod.GET, RUTAS_CATALOGO).permitAll()
                        .requestMatchers(HttpMethod.GET, "/empresa").permitAll()
                        .requestMatchers("/empresa", "/empresa/**").hasRole(Roles.ADMINISTRADOR)
                        .requestMatchers("/productos/*/imagen")
                        .hasAnyRole(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION)
                        .requestMatchers(HttpMethod.PUT, "/productos/*")
                        .hasAnyRole(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION)
                        .requestMatchers(HttpMethod.PATCH, "/productos/*/canales")
                        .hasAnyRole(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION)
                        .requestMatchers("/categorias", "/categorias/**")
                        .hasAnyRole(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION)

                        .requestMatchers(HttpMethod.GET, "/materias-primas/existencias", "/materias-primas/*/existencia")
                        .hasAnyRole(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION, Roles.BODEGUERO, Roles.CAJERO)
                        .requestMatchers(HttpMethod.GET, RUTAS_INVENTARIO)
                        .hasAnyRole(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION, Roles.BODEGUERO)
                        .requestMatchers(RUTAS_INVENTARIO)
                        .hasAnyRole(Roles.ADMINISTRADOR, Roles.BODEGUERO)
                        .requestMatchers(HttpMethod.GET, RUTAS_COMPRAS)
                        .hasAnyRole(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION, Roles.BODEGUERO)
                        .requestMatchers(RUTAS_COMPRAS)
                        .hasAnyRole(Roles.ADMINISTRADOR, Roles.BODEGUERO)
                        .requestMatchers(RUTAS_PRODUCCION)
                        .hasAnyRole(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION)

                        .requestMatchers(HttpMethod.POST, "/ventas/pedido")
                        .hasAnyRole(Roles.CLIENTE, Roles.ADMINISTRADOR)
                        .requestMatchers(HttpMethod.GET, "/ventas/mis-pedidos").authenticated()
                        .requestMatchers(HttpMethod.POST, "/ventas/mostrador")
                        .hasAnyRole(Roles.CAJERO, Roles.ADMINISTRADOR)
                        .requestMatchers(HttpMethod.POST, "/ventas/encargo/*")
                        .hasAnyRole(Roles.CAJERO, Roles.ADMINISTRADOR)
                        .requestMatchers(HttpMethod.GET, "/ventas/tipo")
                        .hasAnyRole(Roles.CAJERO, Roles.DESPACHADOR, Roles.ADMINISTRADOR)
                        .requestMatchers(HttpMethod.POST, "/ventas/cotizar").permitAll()
                        .requestMatchers(HttpMethod.GET, "/ventas/mas-vendidos")
                        .hasAnyRole(Roles.CAJERO, Roles.ADMINISTRADOR)
                        .requestMatchers(HttpMethod.GET, "/ventas/corte")
                        .hasAnyRole(Roles.CAJERO, Roles.ADMINISTRADOR)
                        // HU-68: el auditor consulta cajas, cortes anteriores y sus ventas sin abrir ni cerrar turnos.
                        .requestMatchers(HttpMethod.GET, "/turnos/cajas", "/turnos/cajeros", "/turnos/historial",
                                "/turnos/*", "/turnos/*/ventas")
                        .hasAnyRole(Roles.CAJERO, Roles.ADMINISTRADOR, Roles.AUDITOR)
                        .requestMatchers("/turnos", "/turnos/**")
                        .hasAnyRole(Roles.CAJERO, Roles.ADMINISTRADOR)
                        .requestMatchers(HttpMethod.GET, "/ventas/pedidos")
                        .hasAnyRole(Roles.CAJERO, Roles.DESPACHADOR, Roles.ADMINISTRADOR)
                        .requestMatchers(HttpMethod.PATCH, "/ventas/*/estado", "/ventas/*/avanzar")
                        .hasAnyRole(Roles.CAJERO, Roles.DESPACHADOR, Roles.ADMINISTRADOR)
                        .requestMatchers(HttpMethod.GET, "/ventas/seguimiento").permitAll()
                        .requestMatchers(HttpMethod.POST, "/ventas/*/anular")
                        .hasAnyRole(Roles.CAJERO, Roles.ADMINISTRADOR)
                        .requestMatchers(HttpMethod.GET, "/ventas/cliente/buscar")
                        .hasAnyRole(Roles.CAJERO, Roles.ADMINISTRADOR)
                        .requestMatchers(HttpMethod.GET, "/ventas/cliente")
                        .hasAnyRole(Roles.CAJERO, Roles.DESPACHADOR, Roles.ADMINISTRADOR)
                        // HU-69: el historial filtra por rol en el servidor; el auditor lo consulta todo.
                        .requestMatchers(HttpMethod.GET, "/ventas/historial", "/ventas/*/consulta")
                        .hasAnyRole(Roles.CAJERO, Roles.DESPACHADOR, Roles.ADMINISTRADOR, Roles.AUDITOR)
                        .requestMatchers(HttpMethod.GET, "/ventas/sugerencia-produccion")
                        .hasAnyRole(Roles.DESPACHADOR, Roles.JEFE_PRODUCCION, Roles.ADMINISTRADOR)

                        .requestMatchers(HttpMethod.GET, "/reportes", "/reportes/**")
                        .hasAnyRole(ROLES_REPORTES)
                        .requestMatchers(HttpMethod.GET, "/logs", "/logs/**", "/eventos")
                        .hasAnyRole(Roles.ADMINISTRADOR, Roles.AUDITOR)

                        .requestMatchers(HttpMethod.GET, "/sucursales/mi-sucursal")
                        .hasAnyRole(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION, Roles.BODEGUERO,
                                Roles.CAJERO, Roles.DESPACHADOR)

                        .anyRequest().hasRole(Roles.ADMINISTRADOR))
                .oauth2ResourceServer(recurso -> recurso
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(convertidorRoles()))
                        .authenticationEntryPoint(noAutenticado())
                        .accessDeniedHandler(sinPermisos()))
                .exceptionHandling(errores -> errores
                        .authenticationEntryPoint(noAutenticado())
                        .accessDeniedHandler(sinPermisos()));

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(clave()));
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        return NimbusJwtDecoder.withSecretKey(clave())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    private SecretKey clave() {
        byte[] bytes = propiedades.getJwtSecreto().getBytes(StandardCharsets.UTF_8);
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    private JwtAuthenticationConverter convertidorRoles() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName(CLAIM_ROL);
        roles.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(roles);
        return convertidor;
    }

    private CorsConfigurationSource origenesPermitidos() {
        CorsConfiguration configuracion = new CorsConfiguration();
        configuracion.setAllowedOrigins(propiedades.getOrigenesCors());
        configuracion.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuracion.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-XSRF-TOKEN"));
        // Para que el navegador pueda leer el nombre del archivo de las descargas de reportes.
        configuracion.setExposedHeaders(List.of(HttpHeaders.CONTENT_DISPOSITION));
        configuracion.setAllowCredentials(true);
        configuracion.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/**", configuracion);
        return fuente;
    }

    private AuthenticationEntryPoint noAutenticado() {
        return (solicitud, respuesta, error) -> escribirError(
                respuesta, HttpStatus.UNAUTHORIZED, "Debes iniciar sesion.", "UNAUTHORIZED");
    }

    private AccessDeniedHandler sinPermisos() {
        return (solicitud, respuesta, error) -> escribirError(
                respuesta, HttpStatus.FORBIDDEN, "No tienes permisos para esta accion.", "FORBIDDEN");
    }

    private void escribirError(
            HttpServletResponse respuesta,
            HttpStatus estado,
            String mensaje,
            String codigo
    ) throws IOException {
        respuesta.setStatus(estado.value());
        respuesta.setContentType(MediaType.APPLICATION_JSON_VALUE);
        respuesta.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(respuesta.getOutputStream(),
                ErrorResponse.builder().message(mensaje).code(codigo).build());
    }
}
