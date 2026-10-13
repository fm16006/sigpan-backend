package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.ProducionEstado;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.config.TipoMoviento;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProduccionRequest;
import ues.edu.sv.panaderia.modelo.dto.response.FormulaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoInventarioResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionResponse;
import ues.edu.sv.panaderia.modelo.entity.*;
import ues.edu.sv.panaderia.modelo.mapper.MovimientoInventarioMapper;
import ues.edu.sv.panaderia.modelo.mapper.ProduccionMapper;
import ues.edu.sv.panaderia.repository.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ProduccionService {

    private final ProduccionRepository produccionRepository;
    private final ProductoRepository productoRepository;
    private final MovimientoInventarioRepository movimientoInventarioRepository;
    private final FormulaRepository formulaRepository;
    private final MovimientoInventarioService movimientoInventarioService;
    private final ProduccionMapper produccionMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;

    @Transactional
    public ProduccionResponse crear(ProduccionRequest request) throws JsonProcessingException {

        if (request.getCantidad() == null ||
                request.getCantidad() <= 0) {
            throw new RuntimeException(
                    "La cantidad debe ser mayor que cero"
            );
        }

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() ->
                new RuntimeException(
                        "El producto no existe"
                ));

        Formula formula = formulaRepository.findById(
                request.getFormulaId()
        ).orElseThrow(() ->
                new RuntimeException(
                        "La formula no existe"
                ));

        Produccion produccion =
                produccionMapper.toEntity(
                        request,
                        producto,
                        formula
                );

        produccion =
                produccionRepository.save(produccion);

        logService.guardar(
                TipoEvento.REGISTRO_INFORMACION.name(),
                "se ha registrado una producion para "+producto.getNombre() + " con la formula "+formula.getNombre(),
                objectMapper.writeValueAsString(produccionMapper.toResponse(produccion))
                );
        return produccionMapper.toResponse(produccion);
    }

    @Transactional(readOnly = true)
    public List<ProduccionResponse> listar() {

        return produccionRepository.findAll()
                .stream()
                .map(produccionMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProduccionResponse buscarPorId(Integer id) {

        Produccion produccion =
                produccionRepository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "La producción no existe"
                                ));

        return produccionMapper.toResponse(produccion);
    }

    @Transactional(readOnly = true)
    public List<ProduccionResponse> listarPorProducto(
            Integer productoId
    ) {

        return produccionRepository
                .findByProductoId(productoId)
                .stream()
                .map(produccionMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProduccionResponse> listarPorEstado(
            String estado
    ) {

        return produccionRepository
                .findByEstado(estado)
                .stream()
                .map(produccionMapper::toResponse)
                .toList();
    }

    @Transactional
    public ProduccionResponse cambiarEstado(
            Integer id,
            String estado
    ) throws JsonProcessingException {

        Produccion produccion =
                produccionRepository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "La producción no existe"
                                ));

        //CANCELADO
        if (Objects.equals(produccion.getEstado(), ProducionEstado.TERMINADO.name()) || Objects.equals(produccion.getEstado(), ProducionEstado.CANCELADO.name()) ){
            throw new ConflictoException("No se puede cambiar de estado a una producion "+produccion.getEstado());
        }
        produccion.setEstado(estado);

        produccion =
                produccionRepository.save(produccion);
        //MODIFICAR SALIDAS DE INVENTARIO DE INVENTARIO
        Produccion finalProduccion = produccion;
        produccion.getFormula().getDetalles().forEach(d->{
            MovimientoInventarioRequest mov=new MovimientoInventarioRequest();
            mov.setInventarioId(d.getMateriaPrima().getInventario().getId());
            mov.setTipo(TipoMoviento.SALIDA.name());
            mov.setCantidad(d.getCantidad().multiply(BigDecimal.valueOf(finalProduccion.getCantidad())));
            mov.setMotivo("por la creacion de "+ finalProduccion.getProducto().getNombre());

            try {
                movimientoInventarioService.crear(mov);
            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
        });
        //MODIFICAR ENTRADAS DE INVENTARIO DE PRODUCTO
        MovimientoProductoRequest req=new MovimientoProductoRequest();
        req.setInventarioId(produccion.getProducto().getInventario().getId());
        req.setTipo("ENTRADA");
        req.setCantidad(BigDecimal.valueOf(produccion.getCantidad()).multiply(produccion.getFormula().getCantidadProduccion()));
        req.setMotivo("Producion");
        req.setCostoInicial(calculoDeCosto(produccion.getFormula()));

        movimientoInventarioService.crear(req);
        logService.guardar(
                TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se ha cambiado el estado de la producion",
                objectMapper.writeValueAsString(produccionMapper.toResponse(produccion))
        );
        return produccionMapper.toResponse(produccion);
    }

    @Transactional
    public void eliminar(Integer id) {

        Produccion produccion =
                produccionRepository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "La producción no existe"
                                ));

        produccionRepository.delete(produccion);
    }

    protected BigDecimal calculoDeCosto(Formula formula) {

        BigDecimal costo = BigDecimal.ZERO;

        for (var d : formula.getDetalles()) {

            System.out.println(d.getMateriaPrima().getNombre());
            MovimientoInventario mov = movimientoInventarioRepository
                    .findLastMovimientoByInventarioId(
                            d.getMateriaPrima().getInventario().getId(),
                            PageRequest.of(0, 1)
                    )
                    .stream()
                    .findFirst()
                    .orElse(null);


            BigDecimal costoPorMateriaPrima=mov.getCostoFinal();
            System.out.println("ID inventario: " + d.getMateriaPrima().getInventario().getId());
            System.out.println("Costo final: " + costoPorMateriaPrima);

            BigDecimal materiaNecesaria = d.getCantidad();

            BigDecimal costoMateriaPrima = materiaNecesaria
                    .multiply(costoPorMateriaPrima);

            costo = costo.add(costoMateriaPrima);
        }
        costo= costo.divide(formula.getCantidadProduccion(),4, RoundingMode.HALF_UP);
        return costo;
    }
}
