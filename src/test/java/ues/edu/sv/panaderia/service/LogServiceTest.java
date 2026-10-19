package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import ues.edu.sv.panaderia.modelo.entity.Evento;
import ues.edu.sv.panaderia.modelo.entity.Log;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.mapper.LogMapper;
import ues.edu.sv.panaderia.repository.EventoRepository;
import ues.edu.sv.panaderia.repository.LogRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LogServiceTest {

    @Mock
    private LogRepository logRepository;

    @Mock
    private EventoRepository eventoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    private LogService service;
    private final Usuario admin = Usuario.builder().id(3).nombre("Admin").email("admin@correo.com").build();

    private void prepararService() {
        service = new LogService(logRepository, eventoRepository, usuarioRepository,
                new LogMapper(), new ObjectMapper().findAndRegisterModules());
    }

    private void autenticar() {
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject("3").build();
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(jwt, null, List.of()));
    }

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("registrarCambio guarda el usuario autenticado, el valor anterior y el posterior")
    void registrarCambioGuardaAnteriorYPosterior() throws Exception {
        prepararService();
        autenticar();
        when(usuarioRepository.findById(3)).thenReturn(Optional.of(admin));
        when(eventoRepository.findFirstByTituloOrderByIdAsc("CAMBIO_PRECIO"))
                .thenReturn(Optional.of(Evento.builder().titulo("CAMBIO_PRECIO").build()));
        when(logRepository.save(any(Log.class))).thenAnswer(i -> i.getArgument(0));

        service.registrarCambio("CAMBIO_PRECIO", "Se cambio el precio",
                new BigDecimal("1.00"), new BigDecimal("1.25"));

        ArgumentCaptor<Log> guardado = ArgumentCaptor.forClass(Log.class);
        org.mockito.Mockito.verify(logRepository).save(guardado.capture());
        assertEquals("1.00", guardado.getValue().getValorAnterior());
        assertEquals("1.25", guardado.getValue().getValor());
        assertEquals(admin, guardado.getValue().getUsuario());
        assertEquals("CAMBIO_PRECIO", guardado.getValue().getEvento().getTitulo());
    }

    @Test
    @DisplayName("Un valor anterior nulo se guarda como null (no hay estado previo)")
    void valorAnteriorNulo() throws Exception {
        prepararService();
        autenticar();
        when(usuarioRepository.findById(3)).thenReturn(Optional.of(admin));
        when(eventoRepository.findFirstByTituloOrderByIdAsc("CAMBIO_ROL"))
                .thenReturn(Optional.of(Evento.builder().titulo("CAMBIO_ROL").build()));
        when(logRepository.save(any(Log.class))).thenAnswer(i -> i.getArgument(0));

        service.registrarCambio("CAMBIO_ROL", "Rol asignado", null, "ADMIN");

        ArgumentCaptor<Log> guardado = ArgumentCaptor.forClass(Log.class);
        org.mockito.Mockito.verify(logRepository).save(guardado.capture());
        assertNull(guardado.getValue().getValorAnterior());
        assertEquals("\"ADMIN\"", guardado.getValue().getValor());
    }

    @Test
    @DisplayName("El rango de consulta incluye todo el ultimo dia y excluye el dia siguiente")
    void rangoIncluyeUltimoDia() {
        LogService.Rango rango = LogService.rangoDeFechas(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 18));

        LocalDateTime ultimoInstante = LocalDateTime.of(2026, 10, 18, 23, 59, 59);
        LocalDateTime inicioSiguienteDia = LocalDateTime.of(2026, 10, 19, 0, 0);

        assertEquals(LocalDateTime.of(2026, 10, 1, 0, 0), rango.desde());
        assertEquals(LocalDateTime.of(2026, 10, 19, 0, 0), rango.hasta());
        assertTrue(!ultimoInstante.isBefore(rango.desde()) && ultimoInstante.isBefore(rango.hasta()));
        assertFalse(inicioSiguienteDia.isBefore(rango.hasta()));
    }
}
