package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.AperturaTurnoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.CambioCajeroRequest;
import ues.edu.sv.panaderia.modelo.dto.request.CierreTurnoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CajeroDisponibleResponse;
import ues.edu.sv.panaderia.modelo.dto.response.CambioCajeroResponse;
import ues.edu.sv.panaderia.modelo.dto.response.EstadoCajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.TurnoCajaResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.TurnoCaja;
import ues.edu.sv.panaderia.modelo.entity.TurnoCajaCambio;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.repository.CajaRepository;
import ues.edu.sv.panaderia.repository.TurnoCajaCambioRepository;
import ues.edu.sv.panaderia.repository.TurnoCajaRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** HU-38: apertura y cierre del turno de caja. */
@Service
@RequiredArgsConstructor
public class TurnoCajaService {

    private final TurnoCajaRepository turnoRepository;
    private final CajaRepository cajaRepository;
    private final UsuarioRepository usuarioRepository;
    private final VentaRepository ventaRepository;
    private final InventarioSucursalService inventarioSucursalService;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final Clock reloj;
    private final TurnoCajaCambioRepository cambioRepository;

    /** Roles que pueden tener una caja: los mismos que abren turno en el punto de venta. */
    private static final List<String> ROLES_CAJA = List.of(Roles.CAJERO, Roles.ADMINISTRADOR);

    @Transactional
    public TurnoCajaResponse abrir(AperturaTurnoRequest request, Integer usuarioId) throws JsonProcessingException {

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe."));

        turnoRepository.findFirstByUsuarioIdAndEstado(usuarioId, TurnoCaja.ABIERTO).ifPresent(t -> {
            throw new ConflictoException("Tenés el turno #" + t.getId() + " abierto. Cerralo antes de abrir otro.");
        });

        Caja caja = caja(request.getCajaId());
        turnoRepository.findFirstByCajaIdAndEstado(caja.getId(), TurnoCaja.ABIERTO).ifPresent(t -> {
            throw new ConflictoException("La " + caja.getNombre() + " ya tiene un turno abierto.");
        });

        TurnoCaja turno = turnoRepository.save(TurnoCaja.builder()
                .caja(caja)
                .usuario(usuario)
                .apertura(LocalDateTime.now(reloj))
                .fondoInicial(request.getFondoInicial().setScale(2, RoundingMode.HALF_UP))
                .build());

        TurnoCajaResponse response = resumen(turno);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(),
                "se abrio el turno de caja " + turno.getId(), objectMapper.writeValueAsString(response));
        return response;
    }

    @Transactional(readOnly = true)
    public Optional<TurnoCajaResponse> actual(Integer usuarioId) {

        return turnoRepository.findFirstByUsuarioIdAndEstado(usuarioId, TurnoCaja.ABIERTO).map(this::resumen);
    }

    @Transactional(readOnly = true)
    public TurnoCajaResponse buscar(Integer id, Integer usuarioId, boolean esAdmin) {

        return resumen(propio(id, usuarioId, esAdmin));
    }

    @Transactional
    public TurnoCajaResponse cerrar(Integer id, CierreTurnoRequest request, Integer usuarioId, boolean esAdmin)
            throws JsonProcessingException {

        TurnoCaja turno = propio(id, usuarioId, esAdmin);
        if (!TurnoCaja.ABIERTO.equals(turno.getEstado())) {
            throw new ConflictoException("El turno #" + id + " ya está cerrado.");
        }

        BigDecimal esperado = turno.getFondoInicial().add(VentaService.efectivoNeto(ventas(turno)));
        BigDecimal contado = request.getEfectivoContado().setScale(2, RoundingMode.HALF_UP);

        turno.setEstado(TurnoCaja.CERRADO);
        turno.setCierre(LocalDateTime.now(reloj));
        turno.setEfectivoEsperado(esperado);
        turno.setEfectivoContado(contado);
        turno.setDiferencia(contado.subtract(esperado));
        turno.setObservacion(request.getObservacion());
        Usuario cierra = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe."));
        turno.setCerradoPor(cierra);

        TurnoCajaResponse response = resumen(turno);
        String deOtro = Objects.equals(turno.getUsuario().getId(), usuarioId) ? ""
                : " de " + turno.getUsuario().getNombre() + " (lo cerro " + cierra.getNombre() + ")";
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se cerro el turno de caja " + turno.getId() + deOtro + " con diferencia " + turno.getDiferencia(),
                objectMapper.writeValueAsString(response));
        return response;
    }

    /**
     * HU-68: cambio de cajero sin cerrar el turno. El turno pasa al que recibe; el cambio queda registrado y en la
     * bitacora. Las ventas ya hechas siguen a nombre de quien las cobro. El cajero solo entrega su propio turno; el
     * administrador, cualquiera.
     */
    @Transactional
    public TurnoCajaResponse cambiarCajero(Integer id, CambioCajeroRequest request, Integer usuarioId, boolean esAdmin)
            throws JsonProcessingException {

        TurnoCaja turno = propio(id, usuarioId, esAdmin);
        if (!TurnoCaja.ABIERTO.equals(turno.getEstado())) {
            throw new ConflictoException("El turno #" + id + " ya está cerrado.");
        }
        Usuario anterior = turno.getUsuario();
        Usuario nuevo = usuarioRepository.findById(request.getNuevoCajeroId())
                .orElseThrow(() -> new RecursoNoEncontradoException("El cajero que recibe no existe."));
        if (Objects.equals(nuevo.getId(), anterior.getId())) {
            throw new SolicitudInvalidaException(nuevo.getNombre() + " ya tiene esta caja.");
        }
        if (!Boolean.TRUE.equals(nuevo.getActivo()) || nuevo.getRol() == null
                || !ROLES_CAJA.contains(nuevo.getRol().getNombre())) {
            throw new SolicitudInvalidaException("La caja solo se puede pasar a un cajero activo.");
        }
        turnoRepository.findFirstByUsuarioIdAndEstado(nuevo.getId(), TurnoCaja.ABIERTO).ifPresent(t -> {
            throw new ConflictoException(nuevo.getNombre() + " ya tiene el turno #" + t.getId()
                    + " abierto en " + t.getCaja().getNombre() + ". Tiene que cerrarlo antes de recibir otra caja.");
        });
        Usuario realiza = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe."));

        String nota = request.getNota() == null || request.getNota().isBlank() ? null : request.getNota().trim();
        cambioRepository.save(TurnoCajaCambio.builder()
                .turno(turno)
                .anterior(anterior)
                .nuevo(nuevo)
                .realizadoPor(realiza)
                .fecha(LocalDateTime.now(reloj))
                .nota(nota)
                .build());
        turno.setUsuario(nuevo);

        TurnoCajaResponse response = resumen(turno);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se cambio el cajero del turno de caja " + turno.getId() + " de " + anterior.getNombre() + " a "
                        + nuevo.getNombre() + " (lo hizo " + realiza.getNombre() + ")",
                objectMapper.writeValueAsString(response));
        return response;
    }

    /** HU-68: a quien se le puede pasar una caja: personal de caja activo, sin otro turno abierto. */
    @Transactional(readOnly = true)
    public List<CajeroDisponibleResponse> cajerosDisponibles() {

        return usuarioRepository.findByActivoTrueAndRolNombreInOrderByNombreAsc(ROLES_CAJA).stream()
                .filter(u -> turnoRepository.findFirstByUsuarioIdAndEstado(u.getId(), TurnoCaja.ABIERTO).isEmpty())
                .map(u -> CajeroDisponibleResponse.builder()
                        .id(u.getId()).nombre(u.getNombre()).rol(u.getRol().getNombre()).build())
                .toList();
    }

    /**
     * HU-68: cada caja activa, libre u ocupada, con quien tiene el turno abierto aunque lo haya abierto otro
     * dia. Los montos del turno solo van completos para administracion y auditoria.
     */
    @Transactional(readOnly = true)
    public List<EstadoCajaResponse> estadoCajas(boolean conMontos) {

        Sucursal sucursal = inventarioSucursalService.principal();
        return cajaRepository.findBySucursalIdAndActivoTrueOrderByIdAsc(sucursal.getId()).stream()
                .map(caja -> estado(caja, turnoRepository.findFirstByCajaIdAndEstado(caja.getId(), TurnoCaja.ABIERTO)
                        .orElse(null), conMontos))
                .toList();
    }

    private EstadoCajaResponse estado(Caja caja, TurnoCaja abierto, boolean conMontos) {

        EstadoCajaResponse.EstadoCajaResponseBuilder estado = EstadoCajaResponse.builder()
                .cajaId(caja.getId())
                .caja(caja.getNombre())
                .codigo(caja.getCodigo())
                .ocupada(abierto != null);
        if (abierto == null) {
            return estado.build();
        }
        return estado
                .turnoId(abierto.getId())
                .usuarioId(abierto.getUsuario().getId())
                .usuario(abierto.getUsuario().getNombre())
                .apertura(abierto.getApertura())
                .turno(conMontos ? resumen(abierto) : null)
                .build();
    }

    /** Turnos abiertos en la fecha. El cajero solo ve los suyos. */
    @Transactional(readOnly = true)
    public List<TurnoCajaResponse> listar(LocalDate fecha, Integer usuarioId, boolean esAdmin) {

        LocalDateTime desde = fecha.atStartOfDay();
        LocalDateTime hasta = fecha.plusDays(1).atStartOfDay().minusNanos(1);

        List<TurnoCaja> turnos = esAdmin
                ? turnoRepository.findByAperturaBetweenOrderByAperturaDesc(desde, hasta)
                : turnoRepository.findByUsuarioIdAndAperturaBetweenOrderByAperturaDesc(usuarioId, desde, hasta);
        return turnos.stream().map(this::resumen).toList();
    }

    private TurnoCaja propio(Integer id, Integer usuarioId, boolean esAdmin) {

        TurnoCaja turno = turnoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El turno no existe."));
        if (!esAdmin && !Objects.equals(turno.getUsuario().getId(), usuarioId)) {
            throw new AccesoDenegadoException("El turno pertenece a otro cajero.");
        }
        return turno;
    }

    private Caja caja(Integer cajaId) {

        Sucursal sucursal = inventarioSucursalService.principal();
        if (cajaId == null) {
            return cajaRepository.findFirstBySucursalIdAndActivoTrueOrderByIdAsc(sucursal.getId())
                    .orElseThrow(() -> new SolicitudInvalidaException("No hay cajas activas."));
        }
        Caja caja = cajaRepository.findByIdAndSucursalId(cajaId, sucursal.getId())
                .orElseThrow(() -> new RecursoNoEncontradoException("La caja no existe."));
        if (!Boolean.TRUE.equals(caja.getActivo())) {
            throw new SolicitudInvalidaException("La caja " + caja.getNombre() + " esta desactivada.");
        }
        return caja;
    }

    private List<Venta> ventas(TurnoCaja turno) {

        return turno.getId() == null ? List.of()
                : ventaRepository.findByTurnoIdAndEstado(turno.getId(), VentaService.COMPLETADA);
    }

    private TurnoCajaResponse resumen(TurnoCaja turno) {

        List<Venta> ventas = ventas(turno);
        BigDecimal efectivo = VentaService.efectivoNeto(ventas);
        BigDecimal tarjeta = ventas.stream().map(Venta::getMontoTarjeta).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal total = ventas.stream().map(Venta::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

        return TurnoCajaResponse.builder()
                .id(turno.getId())
                .cajaId(turno.getCaja().getId())
                .caja(turno.getCaja().getNombre())
                .usuarioId(turno.getUsuario().getId())
                .usuario(turno.getUsuario().getNombre())
                .estado(turno.getEstado())
                .apertura(turno.getApertura())
                .fondoInicial(turno.getFondoInicial())
                .cierre(turno.getCierre())
                .cantidadVentas(ventas.size())
                .totalVentas(total)
                .efectivoVentas(efectivo)
                .tarjetaVentas(tarjeta)
                .efectivoEsperado(turno.getEfectivoEsperado() != null
                        ? turno.getEfectivoEsperado() : turno.getFondoInicial().add(efectivo))
                .efectivoContado(turno.getEfectivoContado())
                .diferencia(turno.getDiferencia())
                .observacion(turno.getObservacion())
                .cerradoPorId(turno.getCerradoPor() != null ? turno.getCerradoPor().getId() : null)
                .cerradoPor(turno.getCerradoPor() != null ? turno.getCerradoPor().getNombre() : null)
                .cambios(cambios(turno))
                .build();
    }

    private List<CambioCajeroResponse> cambios(TurnoCaja turno) {

        return turno.getId() == null ? List.of()
                : cambioRepository.findByTurnoIdOrderByFechaAsc(turno.getId()).stream()
                        .map(c -> CambioCajeroResponse.builder()
                                .anterior(c.getAnterior().getNombre())
                                .nuevo(c.getNuevo().getNombre())
                                .realizadoPor(c.getRealizadoPor().getNombre())
                                .fecha(c.getFecha())
                                .nota(c.getNota())
                                .build())
                        .toList();
    }
}
