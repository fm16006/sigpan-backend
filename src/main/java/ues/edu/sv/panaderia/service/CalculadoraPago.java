package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.config.MetodoPago;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** HU-35: valida el cobro de mostrador y calcula el cambio. */
public final class CalculadoraPago {

    public record Pago(MetodoPago metodo, BigDecimal efectivoRecibido, BigDecimal montoTarjeta, BigDecimal cambio) {

        /** Efectivo que queda en caja (lo recibido menos el cambio). */
        public BigDecimal efectivoNeto() {
            return efectivoRecibido.subtract(cambio);
        }
    }

    private CalculadoraPago() {
    }

    /** Sin metodo se asume efectivo exacto. */
    public static Pago cobrar(String metodo, BigDecimal total, BigDecimal efectivoRecibido, BigDecimal montoTarjeta) {

        MetodoPago tipo = metodo(metodo, MetodoPago.EFECTIVO);
        BigDecimal cero = BigDecimal.ZERO.setScale(2);
        total = dinero(total);

        return switch (tipo) {
            case EFECTIVO -> {
                BigDecimal recibido = efectivoRecibido == null ? total : dinero(efectivoRecibido);
                exigirSuficiente(recibido, total);
                yield new Pago(tipo, recibido, cero, recibido.subtract(total));
            }
            case TARJETA -> new Pago(tipo, cero, total, cero);
            case MIXTO -> {
                if (montoTarjeta == null || montoTarjeta.signum() <= 0) {
                    throw new SolicitudInvalidaException("En el pago mixto indicá el monto con tarjeta.");
                }
                BigDecimal tarjeta = dinero(montoTarjeta);
                if (tarjeta.compareTo(total) >= 0) {
                    throw new SolicitudInvalidaException("En el pago mixto la tarjeta debe cubrir menos que el total.");
                }
                BigDecimal resto = total.subtract(tarjeta);
                BigDecimal recibido = efectivoRecibido == null ? resto : dinero(efectivoRecibido);
                exigirSuficiente(recibido.add(tarjeta), total);
                yield new Pago(tipo, recibido, tarjeta, recibido.subtract(resto));
            }
        };
    }

    /** Pedido en linea: se paga al recibir, en efectivo o tarjeta. */
    public static MetodoPago metodoPedido(String metodo) {

        MetodoPago tipo = metodo(metodo, MetodoPago.EFECTIVO);
        if (tipo == MetodoPago.MIXTO) {
            throw new SolicitudInvalidaException("El pedido en línea se paga en efectivo o con tarjeta.");
        }
        return tipo;
    }

    private static MetodoPago metodo(String metodo, MetodoPago porDefecto) {

        if (metodo == null || metodo.isBlank()) {
            return porDefecto;
        }
        try {
            return MetodoPago.valueOf(metodo.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new SolicitudInvalidaException("Método de pago no válido: " + metodo);
        }
    }

    private static void exigirSuficiente(BigDecimal recibido, BigDecimal total) {

        if (recibido.compareTo(total) < 0) {
            throw new SolicitudInvalidaException("El monto recibido ($" + recibido.toPlainString()
                    + ") es menor que el total ($" + total.toPlainString() + ").");
        }
    }

    private static BigDecimal dinero(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}
