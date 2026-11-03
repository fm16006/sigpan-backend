package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.mapper.UsuarioMapper;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConsultasVentaClienteTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private UsuarioMapper usuarioMapper;
    @InjectMocks
    private ConsultasVentaService servicio;

    private Usuario usuario(String rol, boolean activo) {
        Rol r = new Rol();
        r.setNombre(rol);
        return Usuario.builder().rol(r).activo(activo).build();
    }

    @Test
    void encuentraClienteActivoSinImportarMayusculas() {
        Usuario cliente = usuario(Roles.CLIENTE, true);
        UsuarioResponse respuesta = mock(UsuarioResponse.class);
        when(usuarioRepository.findByEmail("ana@pan.sv")).thenReturn(Optional.of(cliente));
        when(usuarioMapper.toResponse(cliente)).thenReturn(respuesta);

        assertSame(respuesta, servicio.clienteActivo(" Ana@Pan.sv "));
    }

    @Test
    void noExponeEmpleados() {
        when(usuarioRepository.findByEmail("caja@pan.sv")).thenReturn(Optional.of(usuario(Roles.CAJERO, true)));

        assertThrows(RecursoNoEncontradoException.class, () -> servicio.clienteActivo("caja@pan.sv"));
    }

    @Test
    void noAceptaClienteInactivo() {
        when(usuarioRepository.findByEmail("ana@pan.sv")).thenReturn(Optional.of(usuario(Roles.CLIENTE, false)));

        assertThrows(RecursoNoEncontradoException.class, () -> servicio.clienteActivo("ana@pan.sv"));
    }
}
