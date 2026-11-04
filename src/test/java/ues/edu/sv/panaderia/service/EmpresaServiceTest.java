package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.EmpresaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.EmpresaResponse;
import ues.edu.sv.panaderia.modelo.entity.Empresa;
import ues.edu.sv.panaderia.modelo.mapper.EmpresaMapper;
import ues.edu.sv.panaderia.repository.EmpresaRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmpresaServiceTest {

    @Mock
    private EmpresaRepository repository;
    @Mock
    private AlmacenamientoService almacenamiento;
    @Mock
    private LogService logService;

    private EmpresaService service;
    private Empresa empresa;

    @BeforeEach
    void preparar() {
        service = new EmpresaService(repository, new EmpresaMapper(), almacenamiento, logService);
        empresa = Empresa.builder()
                .id(1)
                .razonSocial("SigPan, S.A. de C.V.")
                .nombreComercial("Panadería SigPan")
                .nit("0000-000000-000-0")
                .nrc("000000-0")
                .giro("Elaboración y venta de pan")
                .direccion("San Salvador, El Salvador")
                .telefono("0000-0000")
                .logoUrl("https://blob/empresa/viejo.png")
                .logoBlob("empresa/viejo.png")
                .build();
    }

    private EmpresaRequest request() {
        return EmpresaRequest.builder()
                .razonSocial("  Panificadora Nueva, S.A. de C.V. ")
                .nombreComercial("Pan Nuevo")
                .nit("0614-010190-101-3")
                .nrc("123456-7")
                .giro("Panadería")
                .direccion("Santa Tecla")
                .telefono("2222-3333")
                .correo("   ")
                .build();
    }

    @Test
    @DisplayName("actualizar guarda los datos limpios y registra anterior y nuevo en la bitacora")
    void actualizar_registraBitacora() throws Exception {
        when(repository.findById(1)).thenReturn(Optional.of(empresa));
        when(repository.save(any(Empresa.class))).thenAnswer(i -> i.getArgument(0));

        EmpresaResponse respuesta = service.actualizar(request());

        assertEquals("Panificadora Nueva, S.A. de C.V.", respuesta.getRazonSocial());
        assertNull(respuesta.getCorreo());

        ArgumentCaptor<Object> anterior = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> nuevo = ArgumentCaptor.forClass(Object.class);
        verify(logService).registrarCambio(eq("ACTUALIZACION_INFORMACION"), any(), anterior.capture(), nuevo.capture());
        EmpresaService.DatosEmpresa antes = (EmpresaService.DatosEmpresa) anterior.getValue();
        EmpresaService.DatosEmpresa despues = (EmpresaService.DatosEmpresa) nuevo.getValue();
        assertEquals("0000-000000-000-0", antes.nit());
        assertEquals("0614-010190-101-3", despues.nit());
        assertEquals("000000-0", antes.nrc());
        assertEquals("123456-7", despues.nrc());
    }

    @Test
    @DisplayName("HU-36: los datos DTE del emisor se conservan si no vienen y se borran si vienen vacios")
    void actualizar_datosDteDelEmisor() throws Exception {
        empresa.setCodActividad("10711");
        empresa.setDepartamento("05");
        empresa.setMunicipio("11");
        when(repository.findById(1)).thenReturn(Optional.of(empresa));
        when(repository.save(any(Empresa.class))).thenAnswer(i -> i.getArgument(0));

        EmpresaRequest request = request();
        request.setMunicipio(" ");
        request.setTipoEstablecimiento(" 02 ");
        EmpresaResponse respuesta = service.actualizar(request);

        assertEquals("10711", respuesta.getCodActividad());
        assertEquals("05", respuesta.getDepartamento());
        assertNull(respuesta.getMunicipio());
        assertEquals("02", respuesta.getTipoEstablecimiento());
    }

    @Test
    @DisplayName("subir logo guarda el nuevo, borra el blob anterior y registra el cambio")
    void subirLogo() throws Exception {
        when(repository.findById(1)).thenReturn(Optional.of(empresa));
        when(repository.save(any(Empresa.class))).thenAnswer(i -> i.getArgument(0));
        MockMultipartFile archivo = new MockMultipartFile("archivo", "logo.png", "image/png", new byte[20]);
        when(almacenamiento.subirImagen(archivo, "empresa"))
                .thenReturn(new AlmacenamientoService.ArchivoSubido("empresa/nuevo.png", "https://blob/empresa/nuevo.png"));

        EmpresaResponse respuesta = service.subirLogo(archivo);

        assertEquals("https://blob/empresa/nuevo.png", respuesta.getLogoUrl());
        verify(almacenamiento).eliminar("empresa/viejo.png");
        ArgumentCaptor<Object> anterior = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> nuevo = ArgumentCaptor.forClass(Object.class);
        verify(logService).registrarCambio(eq("ACTUALIZACION_INFORMACION"), any(), anterior.capture(), nuevo.capture());
        assertEquals(new EmpresaService.LogoEmpresa("https://blob/empresa/viejo.png"), anterior.getValue());
        assertEquals(new EmpresaService.LogoEmpresa("https://blob/empresa/nuevo.png"), nuevo.getValue());
    }

    @Test
    @DisplayName("si la subida del logo falla, no se toca el logo actual")
    void subirLogo_falla() {
        when(repository.findById(1)).thenReturn(Optional.of(empresa));
        MockMultipartFile archivo = new MockMultipartFile("archivo", "x.txt", "text/plain", new byte[20]);
        when(almacenamiento.subirImagen(archivo, "empresa"))
                .thenThrow(new SolicitudInvalidaException("Formato no permitido."));

        assertThrows(SolicitudInvalidaException.class, () -> service.subirLogo(archivo));

        verify(almacenamiento, never()).eliminar(any());
        verify(repository, never()).save(any());
        assertEquals("empresa/viejo.png", empresa.getLogoBlob());
    }

    @Test
    @DisplayName("quitar logo borra el blob y deja el logo en null")
    void eliminarLogo() throws Exception {
        when(repository.findById(1)).thenReturn(Optional.of(empresa));
        when(repository.save(any(Empresa.class))).thenAnswer(i -> i.getArgument(0));

        EmpresaResponse respuesta = service.eliminarLogo();

        assertNull(respuesta.getLogoUrl());
        verify(almacenamiento).eliminar("empresa/viejo.png");
    }

    @Test
    @DisplayName("si la fila no existe, obtener responde 404")
    void obtener_sinFila() {
        when(repository.findById(1)).thenReturn(Optional.empty());
        assertThrows(RecursoNoEncontradoException.class, () -> service.obtener());
    }

    @Test
    @DisplayName("cambiar solo un campo del IVA queda en la bitacora con valor anterior y posterior")
    void cambiarSoloUnCampoDeIva_registraBitacora() throws Exception {
        when(repository.findById(1)).thenReturn(Optional.of(empresa));
        when(repository.save(any(Empresa.class))).thenAnswer(i -> i.getArgument(0));
        EmpresaRequest request = request();
        request.setIvaIncluido(false);

        EmpresaResponse respuesta = service.actualizar(request);

        assertEquals(false, respuesta.getIvaIncluido());
        assertEquals(true, respuesta.getAplicaIva());
        assertEquals(0, new java.math.BigDecimal("13.00").compareTo(respuesta.getTasaIva()));
        ArgumentCaptor<Object> anterior = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> nuevo = ArgumentCaptor.forClass(Object.class);
        // una vez por los datos generales y otra por el IVA
        verify(logService, org.mockito.Mockito.times(2))
                .registrarCambio(eq("ACTUALIZACION_INFORMACION"), any(), anterior.capture(), nuevo.capture());
        EmpresaService.ConfiguracionIvaLog antes = (EmpresaService.ConfiguracionIvaLog) anterior.getAllValues().get(1);
        EmpresaService.ConfiguracionIvaLog despues = (EmpresaService.ConfiguracionIvaLog) nuevo.getAllValues().get(1);
        assertEquals(true, antes.ivaIncluido());
        assertEquals(false, despues.ivaIncluido());
    }

    @Test
    @DisplayName("la tasa de IVA se guarda con dos decimales y la bitacora trae la tasa anterior y la nueva")
    void cambiarTasa_registraBitacora() throws Exception {
        when(repository.findById(1)).thenReturn(Optional.of(empresa));
        when(repository.save(any(Empresa.class))).thenAnswer(i -> i.getArgument(0));
        EmpresaRequest request = request();
        request.setAplicaIva(true);
        request.setIvaIncluido(true);
        request.setTasaIva(new java.math.BigDecimal("16.5"));

        EmpresaResponse respuesta = service.actualizar(request);

        assertEquals("16.50", respuesta.getTasaIva().toPlainString());
        ArgumentCaptor<Object> anterior = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> nuevo = ArgumentCaptor.forClass(Object.class);
        verify(logService, org.mockito.Mockito.times(2))
                .registrarCambio(eq("ACTUALIZACION_INFORMACION"), any(), anterior.capture(), nuevo.capture());
        assertEquals("13.00", ((EmpresaService.ConfiguracionIvaLog) anterior.getAllValues().get(1)).tasaIva().toPlainString());
        assertEquals("16.50", ((EmpresaService.ConfiguracionIvaLog) nuevo.getAllValues().get(1)).tasaIva().toPlainString());
    }

    @Test
    @DisplayName("desactivar el IVA se guarda y se registra; sin cambios de IVA no hay registro aparte")
    void desactivarIva_yBitacoraSoloSiCambia() throws Exception {
        when(repository.findById(1)).thenReturn(Optional.of(empresa));
        when(repository.save(any(Empresa.class))).thenAnswer(i -> i.getArgument(0));

        // Sin campos de IVA en el request: se conserva la configuracion y solo hay un registro (datos generales)
        service.actualizar(request());
        verify(logService, org.mockito.Mockito.times(1)).registrarCambio(eq("ACTUALIZACION_INFORMACION"), any(), any(), any());

        EmpresaRequest sinIva = request();
        sinIva.setAplicaIva(false);
        EmpresaResponse respuesta = service.actualizar(sinIva);

        assertEquals(false, respuesta.getAplicaIva());
        verify(logService, org.mockito.Mockito.times(3)).registrarCambio(eq("ACTUALIZACION_INFORMACION"), any(), any(), any());
    }
}
