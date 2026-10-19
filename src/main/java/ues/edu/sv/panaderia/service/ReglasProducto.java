package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.entity.Producto;

/** Reglas de negocio que dependen del tipo de producto (HU-58). */
final class ReglasProducto {

    private ReglasProducto() {
    }

    /** Un producto de reventa no se produce: no admite fórmula ni órdenes de producción. */
    static void exigirElaborado(Producto producto) {
        if (producto.esReventa()) {
            throw new SolicitudInvalidaException("El producto '" + producto.getNombre()
                    + "' es de reventa: no admite fórmula ni órdenes de producción. "
                    + "Su existencia aumenta con las compras a proveedores");
        }
    }
}
