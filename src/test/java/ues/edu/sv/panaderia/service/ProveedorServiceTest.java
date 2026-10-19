package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.modelo.dto.request.ProveedorRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProveedorResponse;
import ues.edu.sv.panaderia.modelo.entity.Proveedor;
import ues.edu.sv.panaderia.modelo.mapper.CompraMapper;
import ues.edu.sv.panaderia.repository.CompraRepository;
import ues.edu.sv.panaderia.repository.ProveedorRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProveedorServiceTest {

    @Mock
    private ProveedorRepository proveedorRepository;

    @Mock
    private CompraRepository compraRepository;

    @Mock
    private LogService logService;

    private ProveedorService service;
    private Proveedor molinos;

    @BeforeEach
    void preparar() {
        service = new ProveedorService(proveedorRepository, compraRepository, new CompraMapper(),
                logService, new ObjectMapper().findAndRegisterModules());
        molinos = Proveedor.builder().id(4).nombre("Molinos del Sur").contacto("Ana")
                .telefono("2222-0000").email("ventas@molinos.com").nit("0614-010101-101-1").build();
        lenient().when(proveedorRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        lenient().when(proveedorRepository.resumenDeCompras()).thenReturn(List.of());
    }

    private ProveedorRequest solicitud(String nombre, String nit) {
        return ProveedorRequest.builder().nombre(nombre).contacto("Ana").telefono("2222-0000")
                .email("ventas@molinos.com").nit(nit).build();
    }

    @Test
    @DisplayName("Crear normaliza espacios, deja el NIT vacío como nulo y activa al proveedor")
    void crear() throws Exception {
        ProveedorResponse respuesta = service.crear(solicitud("  Molinos  ", "  "));

        assertEquals("Molinos", respuesta.getNombre());
        assertNull(respuesta.getNit());
        assertTrue(respuesta.getActivo());
        assertEquals(0L, respuesta.getCompras());
    }

    @Test
    @DisplayName("Un nombre repetido responde 409")
    void nombreDuplicado() {
        when(proveedorRepository.existsByNombreIgnoreCase("Molinos")).thenReturn(true);

        assertThrows(ConflictoException.class, () -> service.crear(solicitud("Molinos", null)));
        verify(proveedorRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un NIT repetido de otro proveedor responde 409 al actualizar")
    void nitDuplicadoAlActualizar() {
        when(proveedorRepository.findById(4)).thenReturn(Optional.of(molinos));
        when(proveedorRepository.existsByNombreIgnoreCaseAndIdNot("Molinos del Sur", 4)).thenReturn(false);
        when(proveedorRepository.existsByNitAndIdNot("123", 4)).thenReturn(true);

        assertThrows(ConflictoException.class, () -> service.actualizar(4, solicitud("Molinos del Sur", "123")));
    }

    @Test
    @DisplayName("Eliminar un proveedor con compras lo desactiva en lugar de borrarlo")
    void eliminarConComprasDesactiva() throws Exception {
        when(proveedorRepository.findById(4)).thenReturn(Optional.of(molinos));
        when(compraRepository.existsByProveedorId(4)).thenReturn(true);

        service.eliminar(4);

        assertFalse(molinos.getActivo());
        verify(proveedorRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Eliminar un proveedor sin compras lo borra")
    void eliminarSinCompras() throws Exception {
        when(proveedorRepository.findById(4)).thenReturn(Optional.of(molinos));
        when(compraRepository.existsByProveedorId(4)).thenReturn(false);

        service.eliminar(4);

        verify(proveedorRepository).delete(molinos);
    }

    @Test
    @DisplayName("El listado filtra por estado y texto")
    void listarFiltra() {
        Proveedor inactivo = Proveedor.builder().id(5).nombre("Lácteos").contacto("Luis")
                .telefono("1").email("a@b.c").activo(false).build();
        when(proveedorRepository.findAll()).thenReturn(List.of(molinos, inactivo));

        assertEquals(1, service.listar(true, null).size());
        assertEquals("Lácteos", service.listar(false, "lácteo").get(0).getNombre());
        assertEquals(1, service.listar(null, "0614").size());
        assertEquals(2, service.listar(null, null).size());
    }
}
