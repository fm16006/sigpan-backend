package ues.edu.sv.panaderia.config;

import ues.edu.sv.panaderia.modelo.entity.Venta;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** HU-41: estados del pedido en linea y saltos permitidos. */
public final class EstadosPedido {

    public static final String PENDIENTE = "PENDIENTE";
    public static final String CONFIRMADO = "CONFIRMADO";
    public static final String EN_PREPARACION = "EN_PREPARACION";
    public static final String LISTO = "LISTO";
    public static final String EN_RUTA = "EN_RUTA";
    public static final String EN_ESPERA_RETIRO = "EN_ESPERA_RETIRO";
    public static final String ENTREGADO = "ENTREGADO";
    public static final String CANCELADO = "CANCELADO";

    public static final String RETIRO = "RETIRO";
    public static final String ENTREGA = "ENTREGA";

    /** En el orden del ciclo. */
    /** Estados en los que la produccion del pedido ya esta hecha. */
    public static final List<String> ENTREGA_LISTA = List.of(LISTO, EN_RUTA, EN_ESPERA_RETIRO, ENTREGADO);

    public static final List<String> TODOS = List.of(PENDIENTE, CONFIRMADO, EN_PREPARACION, LISTO,
            EN_RUTA, EN_ESPERA_RETIRO, ENTREGADO, CANCELADO);

    public static final List<String> EN_CURSO = List.of(PENDIENTE, CONFIRMADO, EN_PREPARACION, LISTO,
            EN_RUTA, EN_ESPERA_RETIRO);

    private static final Map<String, String> AVANCE = Map.of(
            PENDIENTE, CONFIRMADO,
            CONFIRMADO, EN_PREPARACION,
            EN_PREPARACION, LISTO,
            EN_RUTA, ENTREGADO,
            EN_ESPERA_RETIRO, ENTREGADO);

    private EstadosPedido() {
    }

    /** Siguiente estado natural; nulo si el pedido termino o no es en linea. */
    public static String siguiente(Venta venta) {

        if (venta.getTipo() == null || !("EN_LINEA".equals(venta.getTipo()) || "ENCARGO".equals(venta.getTipo()))) {
            return null;
        }
        if (LISTO.equals(venta.getEstado())) {
            return ENTREGA.equals(venta.getModalidad()) ? EN_RUTA : EN_ESPERA_RETIRO;
        }
        return AVANCE.get(venta.getEstado());
    }

    public static Set<String> permitidos(Venta venta) {

        String siguiente = siguiente(venta);
        if (siguiente == null) {
            return Set.of();
        }
        return Set.of(siguiente, CANCELADO);
    }

    public static String etiqueta(String estado) {
        return switch (estado) {
            case PENDIENTE -> "Recibido";
            case CONFIRMADO -> "Confirmado";
            case EN_PREPARACION -> "En producción";
            case LISTO -> "Listo";
            case EN_RUTA -> "En ruta";
            case EN_ESPERA_RETIRO -> "En espera de retiro";
            case ENTREGADO -> "Entregado";
            case CANCELADO -> "Cancelado";
            default -> estado;
        };
    }
}
