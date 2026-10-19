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
                        String giro, String direccion, String telefono, String correo) {
        static DatosEmpresa de(Empresa e) {
            return new DatosEmpresa(e.getRazonSocial(), e.getNombreComercial(), e.getNit(), e.getNrc(),
                    e.getGiro(), e.getDireccion(), e.getTelefono(), e.getCorreo());
        }
    }

    record LogoEmpresa(String logoUrl) {
    }

    @Transactional(readOnly = true)
    public EmpresaResponse obtener() {
        return empresaMapper.toResponse(buscar());
    }

    @Transactional
    public EmpresaResponse actualizar(EmpresaRequest request) throws JsonProcessingException {
        Empresa empresa = buscar();
        DatosEmpresa anterior = DatosEmpresa.de(empresa);

        empresaMapper.updateEntity(empresa, request);
        empresa = empresaRepository.save(empresa);

        logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se actualizaron los datos de la empresa", anterior, DatosEmpresa.de(empresa));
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
