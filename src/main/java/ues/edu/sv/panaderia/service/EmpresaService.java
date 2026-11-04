package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.dto.request.EmpresaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.EmpresaResponse;
import ues.edu.sv.panaderia.modelo.entity.Empresa;
import ues.edu.sv.panaderia.modelo.mapper.EmpresaMapper;
import ues.edu.sv.panaderia.repository.EmpresaRepository;

import java.math.BigDecimal;

/** Datos de la empresa (una sola fila) y su logo. Cada cambio queda en la bitacora. */
@Service
@RequiredArgsConstructor
public class EmpresaService {

    private static final String CARPETA_LOGO = "empresa";

    private final EmpresaRepository empresaRepository;
    private final EmpresaMapper empresaMapper;
    private final AlmacenamientoService almacenamiento;
    private final LogService logService;

    /**
     * Lo que se guarda en la bitacora. No incluye el logo (se registra aparte) para
     * no pasar el limite de la columna "valor".
     */
    record DatosEmpresa(String razonSocial, String nombreComercial, String nit, String nrc,
                        String giro, String direccion, String telefono, String correo,
                        String codActividad, String departamento, String municipio, String tipoEstablecimiento) {
        static DatosEmpresa de(Empresa e) {
            return new DatosEmpresa(e.getRazonSocial(), e.getNombreComercial(), e.getNit(), e.getNrc(),
                    e.getGiro(), e.getDireccion(), e.getTelefono(), e.getCorreo(),
                    e.getCodActividad(), e.getDepartamento(), e.getMunicipio(), e.getTipoEstablecimiento());
        }
    }

    record LogoEmpresa(String logoUrl) {
    }

    /** Configuracion del IVA tal como se guarda en la bitacora (valor anterior y posterior). */
    record ConfiguracionIvaLog(boolean aplicaIva, boolean ivaIncluido, BigDecimal tasaIva) {
        static ConfiguracionIvaLog de(Empresa e) {
            return new ConfiguracionIvaLog(!Boolean.FALSE.equals(e.getAplicaIva()),
                    !Boolean.FALSE.equals(e.getIvaIncluido()), e.getTasaIva());
        }

        /** compareTo: 13 y 13.00 son la misma tasa. */
        boolean igualA(ConfiguracionIvaLog otra) {
            return aplicaIva == otra.aplicaIva && ivaIncluido == otra.ivaIncluido
                    && tasaIva.compareTo(otra.tasaIva) == 0;
        }
    }

    @Transactional(readOnly = true)
    public EmpresaResponse obtener() {
        return empresaMapper.toResponse(buscar());
    }

    @Transactional
    public EmpresaResponse actualizar(EmpresaRequest request) throws JsonProcessingException {
        Empresa empresa = buscar();
        DatosEmpresa anterior = DatosEmpresa.de(empresa);
        ConfiguracionIvaLog ivaAnterior = ConfiguracionIvaLog.de(empresa);

        empresaMapper.updateEntity(empresa, request);
        empresa = empresaRepository.save(empresa);

        logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se actualizaron los datos de la empresa", anterior, DatosEmpresa.de(empresa));

        // El IVA tiene su propio registro: aunque cambie un solo campo queda el valor anterior y el nuevo.
        ConfiguracionIvaLog ivaNuevo = ConfiguracionIvaLog.de(empresa);
        if (!ivaAnterior.igualA(ivaNuevo)) {
            logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                    "se cambió la configuración del IVA de la empresa (aplica el cambio desde la próxima venta)",
                    ivaAnterior, ivaNuevo);
        }
        return empresaMapper.toResponse(empresa);
    }

    @Transactional
    public EmpresaResponse subirLogo(MultipartFile archivo) throws JsonProcessingException {
        Empresa empresa = buscar();
        String urlAnterior = empresa.getLogoUrl();
        String blobAnterior = empresa.getLogoBlob();

        AlmacenamientoService.ArchivoSubido subido = almacenamiento.subirImagen(archivo, CARPETA_LOGO);
        empresa.setLogoBlob(subido.nombreBlob());
        empresa.setLogoUrl(subido.url());
        empresa = empresaRepository.save(empresa);

        // Se borra despues de guardar: si falla la subida, el logo viejo sigue sirviendo.
        almacenamiento.eliminar(blobAnterior);
        logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se cambió el logo de la empresa",
                new LogoEmpresa(urlAnterior), new LogoEmpresa(empresa.getLogoUrl()));
        return empresaMapper.toResponse(empresa);
    }

    @Transactional
    public EmpresaResponse eliminarLogo() throws JsonProcessingException {
        Empresa empresa = buscar();
        String urlAnterior = empresa.getLogoUrl();

        almacenamiento.eliminar(empresa.getLogoBlob());
        empresa.setLogoBlob(null);
        empresa.setLogoUrl(null);
        empresa = empresaRepository.save(empresa);

        logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se quitó el logo de la empresa", new LogoEmpresa(urlAnterior), new LogoEmpresa(null));
        return empresaMapper.toResponse(empresa);
    }

    private Empresa buscar() {
        return empresaRepository.findById(Empresa.ID_UNICO)
                .orElseThrow(() -> new RecursoNoEncontradoException("Los datos de la empresa no están configurados."));
    }
}
