package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.AlcancePromocion;
import ues.edu.sv.panaderia.modelo.dto.request.PromocionRequest;
import ues.edu.sv.panaderia.modelo.dto.response.PromocionResponse;
import ues.edu.sv.panaderia.modelo.entity.Promocion;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Component
public class PromocionMapper {

    public Promocion toEntity(PromocionRequest request) {

        return Promocion.builder()
                .nombre(request.getNombre())
                .descripcion(request.getDescripcion())
                .tipo(request.getTipoDescuento())
                .valor(request.getValorDescuento())
                .fechaInicio(inicioVigencia(request))
                .fechaFin(finVigencia(request))
                .prioridad(prioridad(request))
                .activo(true)
                .alcance(alcance(request, AlcancePromocion.PRODUCTOS))
                .build();
    }

    public void updateEntity(
            Promocion promocion,
            PromocionRequest request
    ) {

        promocion.setNombre(request.getNombre());
        promocion.setDescripcion(request.getDescripcion());
        promocion.setTipo(request.getTipoDescuento());
        promocion.setValor(request.getValorDescuento());
        promocion.setFechaInicio(inicioVigencia(request));
        promocion.setFechaFin(finVigencia(request));
        promocion.setPrioridad(prioridad(request));
        promocion.setAlcance(alcance(request, promocion.getAlcance()));
    }

    /** Respuesta sin el detalle del alcance (ids ni nombres); para quien solo necesita los datos base. */
    public PromocionResponse toResponse(
            Promocion promocion
    ) {

        return toResponse(promocion, List.of(), List.of(), List.of());
    }

    public PromocionResponse toResponse(
            Promocion promocion,
            List<Integer> productoIds,
            List<Integer> categoriaIds,
            List<String> categorias
    ) {

        return PromocionResponse.builder()
                .id(promocion.getId())
                .nombre(promocion.getNombre())
                .descripcion(promocion.getDescripcion())
                .tipoDescuento(promocion.getTipo())
                .valorDescuento(promocion.getValor())
                .fechaInicio(promocion.getFechaInicio())
                .fechaFin(promocion.getFechaFin())
                .prioridad(promocion.getPrioridad())
                .activo(promocion.getActivo())
                .alcance((promocion.getAlcance() == null ? AlcancePromocion.PRODUCTOS : promocion.getAlcance()).name())
                .productoIds(productoIds)
                .categoriaIds(categoriaIds)
                .categorias(categorias)
                .build();
    }

    /** Con mes completo el inicio es el primer dia de ese mes; si no, la fecha del request. */
    public static LocalDate inicioVigencia(PromocionRequest request) {
        return tieneMes(request)
                ? YearMonth.parse(request.getMes()).atDay(1)
                : request.getFechaInicio();
    }

    /** Con mes completo el fin es el ultimo dia de ese mes; si no, la fecha del request. */
    public static LocalDate finVigencia(PromocionRequest request) {
        return tieneMes(request)
                ? YearMonth.parse(request.getMes()).atEndOfMonth()
                : request.getFechaFin();
    }

    private static boolean tieneMes(PromocionRequest request) {
        return request.getMes() != null && !request.getMes().isBlank();
    }

    /** El alcance pedido; si el request no lo trae se conserva `actual`. */
    private static AlcancePromocion alcance(PromocionRequest request, AlcancePromocion actual) {
        return request.getAlcance() == null || request.getAlcance().isBlank()
                ? (actual == null ? AlcancePromocion.PRODUCTOS : actual)
                : AlcancePromocion.valueOf(request.getAlcance());
    }

    private static Integer prioridad(PromocionRequest request) {
        return request.getPrioridad() != null ? request.getPrioridad() : 0;
    }
}
