package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.AperturaTurnoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.CierreTurnoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.TurnoCajaResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.TurnoCaja;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.repository.CajaRepository;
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

        TurnoCajaResponse response = resumen(turno);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se cerro el turno de caja " + turno.getId() + " con diferencia " + turno.getDiferencia(),
                objectMapper.writeValueAsString(response));
        return response;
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
                .build();
    }
}
