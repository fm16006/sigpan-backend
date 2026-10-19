package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.dto.request.CajaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.SucursalRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.SucursalResponse;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.mapper.SucursalMapper;
import ues.edu.sv.panaderia.modelo.mapper.UsuarioMapper;
import ues.edu.sv.panaderia.repository.CajaRepository;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.util.List;

/**
 * Sucursales y sus cajas. La bitacora guarda el estado anterior y el posterior de cada cambio.
 */
@Service
@RequiredArgsConstructor
public class SucursalService {

    /** Caja que se crea junto con cada sucursal nueva. */
    static final String CAJA_INICIAL_NOMBRE = "Caja 01";
    static final String CAJA_INICIAL_CODIGO = "C01";

    private final SucursalRepository sucursalRepository;
    private final CajaRepository cajaRepository;
    private final UsuarioRepository usuarioRepository;
    private final SucursalMapper sucursalMapper;
    private final UsuarioMapper usuarioMapper;
    private final LogService logService;

    // =========================
    // SUCURSALES
    // =========================

    @Transactional(readOnly = true)
    public List<SucursalResponse> listar() {

        return sucursalRepository.findAllByOrderByNombreAsc().stream()
                .map(sucursal -> respuesta(sucursal, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public SucursalResponse buscarPorId(Integer id) {

        return respuesta(buscar(id), false);
    }

    /** Sucursal del usuario de la sesion, con sus cajas activas (para abrir el punto de venta). */
    @Transactional(readOnly = true)
    public SucursalResponse miSucursal(Integer usuarioId) {

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe."));

        if (usuario.getSucursal() == null) {
            throw new RecursoNoEncontradoException("Tu usuario no tiene una sucursal asignada.");
        }

        return respuesta(usuario.getSucursal(), true);
    }

    @Transactional
    public SucursalResponse crear(SucursalRequest request) throws JsonProcessingException {

        validarCodigo(request.getCodigo(), null);

        Sucursal sucursal = sucursalRepository.save(sucursalMapper.toEntity(request));

        cajaRepository.save(Caja.builder()
                .sucursal(sucursal)
                .nombre(CAJA_INICIAL_NOMBRE)
                .codigo(CAJA_INICIAL_CODIGO)
                .activo(true)
                .build());

        SucursalResponse creada = respuesta(sucursal, false);
        logService.registrarCambio(TipoEvento.REGISTRO_INFORMACION.name(),
                "Se creo la sucursal " + sucursal.getNombre(), null, creada);
        return creada;
    }

    @Transactional
    public SucursalResponse actualizar(Integer id, SucursalRequest request) throws JsonProcessingException {

        Sucursal sucursal = buscar(id);
        validarCodigo(request.getCodigo(), id);

        SucursalResponse anterior = respuesta(sucursal, false);

        if (Boolean.FALSE.equals(request.getActivo()) && Boolean.TRUE.equals(sucursal.getActivo())) {
            validarDesactivacion(sucursal);
        }

        sucursalMapper.updateEntity(sucursal, request);
        sucursal = sucursalRepository.save(sucursal);

        SucursalResponse nueva = respuesta(sucursal, false);
        logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "Se actualizo la sucursal " + sucursal.getNombre(), anterior, nueva);
        return nueva;
    }

    @Transactional
    public void desactivar(Integer id) throws JsonProcessingException {

        Sucursal sucursal = buscar(id);
        if (!Boolean.TRUE.equals(sucursal.getActivo())) {
            return;
        }

        validarDesactivacion(sucursal);
        SucursalResponse anterior = respuesta(sucursal, false);

        sucursal.setActivo(false);
        sucursalRepository.save(sucursal);

        logService.registrarCambio(TipoEvento.ELIMINAR_INFORMACION.name(),
                "Se desactivo la sucursal " + sucursal.getNombre(), anterior, respuesta(sucursal, false));
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> usuarios(Integer id) {

        buscar(id);
        return usuarioRepository.findBySucursalIdOrderByNombreAsc(id).stream()
                .map(usuarioMapper::toResponse)
                .toList();
    }

    // =========================
    // CAJAS
    // =========================

    @Transactional(readOnly = true)
    public List<CajaResponse> listarCajas(Integer sucursalId) {

        buscar(sucursalId);
        return cajaRepository.findBySucursalIdOrderByCodigoAsc(sucursalId).stream()
                .map(sucursalMapper::toResponse)
                .toList();
    }

    @Transactional
    public CajaResponse crearCaja(Integer sucursalId, CajaRequest request) throws JsonProcessingException {

        Sucursal sucursal = buscar(sucursalId);
        validarCaja(sucursalId, request, null);

        Caja caja = cajaRepository.save(sucursalMapper.toEntity(sucursal, request));

        CajaResponse creada = sucursalMapper.toResponse(caja);
        logService.registrarCambio(TipoEvento.REGISTRO_INFORMACION.name(),
                "Se creo la caja " + caja.getNombre() + " de la sucursal " + sucursal.getNombre(), null, creada);
        return creada;
    }

    @Transactional
    public CajaResponse actualizarCaja(Integer sucursalId, Integer cajaId, CajaRequest request)
            throws JsonProcessingException {

        Caja caja = buscarCaja(sucursalId, cajaId);
        validarCaja(sucursalId, request, cajaId);

        CajaResponse anterior = sucursalMapper.toResponse(caja);

        if (Boolean.FALSE.equals(request.getActivo()) && Boolean.TRUE.equals(caja.getActivo())) {
            validarDesactivacionCaja(caja);
        }

        sucursalMapper.updateEntity(caja, request);
        caja = cajaRepository.save(caja);

        CajaResponse nueva = sucursalMapper.toResponse(caja);
        logService.registrarCambio(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "Se actualizo la caja " + caja.getNombre() + " de la sucursal " + caja.getSucursal().getNombre(),
                anterior, nueva);
        return nueva;
    }

    @Transactional
    public void desactivarCaja(Integer sucursalId, Integer cajaId) throws JsonProcessingException {

        Caja caja = buscarCaja(sucursalId, cajaId);
        if (!Boolean.TRUE.equals(caja.getActivo())) {
            return;
        }

        validarDesactivacionCaja(caja);
        CajaResponse anterior = sucursalMapper.toResponse(caja);

        caja.setActivo(false);
        cajaRepository.save(caja);

        logService.registrarCambio(TipoEvento.ELIMINAR_INFORMACION.name(),
                "Se desactivo la caja " + caja.getNombre() + " de la sucursal " + caja.getSucursal().getNombre(),
                anterior, sucursalMapper.toResponse(caja));
    }

    // =========================
    // REGLAS
    // =========================

    private Sucursal buscar(Integer id) {

        return sucursalRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La sucursal no existe."));
    }

    private Caja buscarCaja(Integer sucursalId, Integer cajaId) {

        buscar(sucursalId);
        return cajaRepository.findByIdAndSucursalId(cajaId, sucursalId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La caja no existe en esta sucursal."));
    }

    private void validarCodigo(String codigo, Integer idActual) {

        String normalizado = codigo.trim();
        boolean repetido = idActual == null
                ? sucursalRepository.existsByCodigoIgnoreCase(normalizado)
                : sucursalRepository.existsByCodigoIgnoreCaseAndIdNot(normalizado, idActual);

        if (repetido) {
            throw new ConflictoException("Ya existe una sucursal con el codigo " + normalizado.toUpperCase() + ".");
        }
    }

    private void validarCaja(Integer sucursalId, CajaRequest request, Integer idActual) {

        String codigo = request.getCodigo().trim();
        String nombre = request.getNombre().trim();

        boolean codigoRepetido = idActual == null
                ? cajaRepository.existsBySucursalIdAndCodigoIgnoreCase(sucursalId, codigo)
                : cajaRepository.existsBySucursalIdAndCodigoIgnoreCaseAndIdNot(sucursalId, codigo, idActual);
        if (codigoRepetido) {
            throw new ConflictoException("Ya existe una caja con el codigo " + codigo.toUpperCase()
                    + " en esta sucursal.");
        }

        boolean nombreRepetido = idActual == null
                ? cajaRepository.existsBySucursalIdAndNombreIgnoreCase(sucursalId, nombre)
                : cajaRepository.existsBySucursalIdAndNombreIgnoreCaseAndIdNot(sucursalId, nombre, idActual);
        if (nombreRepetido) {
            throw new ConflictoException("Ya existe una caja llamada " + nombre + " en esta sucursal.");
        }
    }

    private void validarDesactivacion(Sucursal sucursal) {

        if (sucursalRepository.countByActivoTrue() <= 1) {
            throw new ConflictoException("No se puede desactivar la unica sucursal activa.");
        }

        long usuarios = usuarioRepository.countBySucursalIdAndActivoTrue(sucursal.getId());
        if (usuarios > 0) {
            throw new ConflictoException("La sucursal tiene " + usuarios
                    + (usuarios == 1 ? " usuario activo asignado" : " usuarios activos asignados")
                    + ". Reasignalos antes de desactivarla.");
        }
    }

    private void validarDesactivacionCaja(Caja caja) {

        if (cajaRepository.countBySucursalIdAndActivoTrue(caja.getSucursal().getId()) <= 1) {
            throw new ConflictoException("La sucursal necesita al menos una caja activa.");
        }
    }

    private SucursalResponse respuesta(Sucursal sucursal, boolean soloCajasActivas) {

        List<Caja> cajas = soloCajasActivas
                ? cajaRepository.findBySucursalIdAndActivoTrueOrderByIdAsc(sucursal.getId())
                : cajaRepository.findBySucursalIdOrderByCodigoAsc(sucursal.getId());

        return sucursalMapper.toResponse(sucursal,
                usuarioRepository.countBySucursalIdAndActivoTrue(sucursal.getId()), cajas);
    }
}
