package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.CajaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CajaAdminResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.TurnoCaja;
import ues.edu.sv.panaderia.repository.CajaRepository;
import ues.edu.sv.panaderia.repository.TurnoCajaRepository;

import java.util.List;
import java.util.Objects;

/**
 * Administracion de las cajas de la sucursal: agregar, renombrar, quitar (desactivar) y volver a activar.
 * Una caja no se borra porque sus ventas y turnos la referencian; quitarla la saca del punto de venta.
 */
@Service
@RequiredArgsConstructor
public class CajaService {

    private final CajaRepository cajaRepository;
    private final TurnoCajaRepository turnoRepository;
    private final InventarioSucursalService inventarioSucursalService;
    private final LogService logService;
    private final ObjectMapper objectMapper;

    /** Todas las cajas de la sucursal, activas o no, con quien tiene cada una abierta. */
    @Transactional(readOnly = true)
    public List<CajaAdminResponse> listar() {

        Sucursal sucursal = inventarioSucursalService.principal();
        return cajaRepository.findBySucursalIdOrderByIdAsc(sucursal.getId()).stream().map(this::respuesta).toList();
    }

    @Transactional
    public CajaAdminResponse crear(CajaRequest request) throws JsonProcessingException {

        Sucursal sucursal = inventarioSucursalService.principal();
        String nombre = nombre(request);
        cajaRepository.findFirstBySucursalIdAndNombreIgnoreCase(sucursal.getId(), nombre).ifPresent(c -> {
            throw new ConflictoException(Boolean.TRUE.equals(c.getActivo())
                    ? "Ya existe la " + c.getNombre() + "."
                    : "La " + c.getNombre() + " existe pero esta quitada. Activala en lugar de crear otra.");
        });

        Caja caja = cajaRepository.save(Caja.builder()
                .sucursal(sucursal)
                .nombre(nombre)
                .codigo(siguienteCodigo(sucursal))
                .activo(true)
                .build());

        CajaAdminResponse response = respuesta(caja);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(),
                "se agrego la caja " + caja.getNombre(), objectMapper.writeValueAsString(response));
        return response;
    }

    @Transactional
    public CajaAdminResponse renombrar(Integer id, CajaRequest request) throws JsonProcessingException {

        Caja caja = buscar(id);
        String nombre = nombre(request);
        cajaRepository.findFirstBySucursalIdAndNombreIgnoreCase(caja.getSucursal().getId(), nombre)
                .filter(otra -> !Objects.equals(otra.getId(), caja.getId()))
                .ifPresent(otra -> {
                    throw new ConflictoException("Ya existe una caja llamada " + otra.getNombre() + ".");
                });
        String anterior = caja.getNombre();
        caja.setNombre(nombre);

        CajaAdminResponse response = respuesta(caja);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se renombro la caja " + anterior + " a " + nombre, objectMapper.writeValueAsString(response));
        return response;
    }

    /** Quita la caja del punto de venta. No se puede con un turno abierto ni si es la ultima activa. */
    @Transactional
    public CajaAdminResponse desactivar(Integer id) throws JsonProcessingException {

        Caja caja = buscar(id);
        if (!Boolean.TRUE.equals(caja.getActivo())) {
            return respuesta(caja);
        }
        turnoRepository.findFirstByCajaIdAndEstado(caja.getId(), TurnoCaja.ABIERTO).ifPresent(t -> {
            throw new ConflictoException("La " + caja.getNombre() + " tiene el turno de "
                    + t.getUsuario().getNombre() + " abierto. Cerralo antes de quitar la caja.");
        });
        if (cajaRepository.countBySucursalIdAndActivoTrue(caja.getSucursal().getId()) <= 1) {
            throw new ConflictoException("La " + caja.getNombre() + " es la unica caja activa. "
                    + "Agrega otra antes de quitarla.");
        }
        caja.setActivo(false);

        CajaAdminResponse response = respuesta(caja);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se quito la caja " + caja.getNombre(), objectMapper.writeValueAsString(response));
        return response;
    }

    @Transactional
    public CajaAdminResponse activar(Integer id) throws JsonProcessingException {

        Caja caja = buscar(id);
        if (Boolean.TRUE.equals(caja.getActivo())) {
            return respuesta(caja);
        }
        caja.setActivo(true);

        CajaAdminResponse response = respuesta(caja);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se activo la caja " + caja.getNombre(), objectMapper.writeValueAsString(response));
        return response;
    }

    private Caja buscar(Integer id) {

        Sucursal sucursal = inventarioSucursalService.principal();
        return cajaRepository.findByIdAndSucursalId(id, sucursal.getId())
                .orElseThrow(() -> new RecursoNoEncontradoException("La caja no existe."));
    }

    private static String nombre(CajaRequest request) {

        String nombre = request.getNombre() == null ? "" : request.getNombre().trim().replaceAll("\\s+", " ");
        if (nombre.isEmpty()) {
            throw new SolicitudInvalidaException("El nombre de la caja es obligatorio.");
        }
        return nombre;
    }

    /** C01, C02, ... el primero libre a partir de la cantidad de cajas que ya tiene la sucursal. */
    private String siguienteCodigo(Sucursal sucursal) {

        int numero = cajaRepository.findBySucursalIdOrderByIdAsc(sucursal.getId()).size() + 1;
        String codigo = String.format("C%02d", numero);
        while (cajaRepository.existsBySucursalIdAndCodigo(sucursal.getId(), codigo)) {
            codigo = String.format("C%02d", ++numero);
        }
        return codigo;
    }

    private CajaAdminResponse respuesta(Caja caja) {

        TurnoCaja abierto = caja.getId() == null ? null
                : turnoRepository.findFirstByCajaIdAndEstado(caja.getId(), TurnoCaja.ABIERTO).orElse(null);
        return CajaAdminResponse.builder()
                .id(caja.getId())
                .nombre(caja.getNombre())
                .codigo(caja.getCodigo())
                .activo(caja.getActivo())
                .ocupada(abierto != null)
                .turnoId(abierto != null ? abierto.getId() : null)
                .usuario(abierto != null ? abierto.getUsuario().getNombre() : null)
                .build();
    }
}
