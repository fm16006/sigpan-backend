package ues.edu.sv.panaderia.reportes.modelo;

/** Tipo de dato de una columna: define el formato en pantalla, en el PDF y en la hoja de calculo. */
public enum TipoColumna {
    TEXTO(Alineacion.IZQUIERDA, 3),
    ENTERO(Alineacion.DERECHA, 2),
    DECIMAL(Alineacion.DERECHA, 2),
    MONEDA(Alineacion.DERECHA, 3),
    /** Monto unitario con 4 decimales: costos de insumos baratos (por gramo, por mililitro). */
    COSTO(Alineacion.DERECHA, 3),
    /** Cantidad física con 3 decimales (kg, l): las existencias y consumos se guardan con 3. */
    CANTIDAD(Alineacion.DERECHA, 2),
    FECHA(Alineacion.CENTRO, 2),
    PORCENTAJE(Alineacion.DERECHA, 2);

    private final Alineacion alineacionPorDefecto;
    private final int pesoPorDefecto;

    TipoColumna(Alineacion alineacionPorDefecto, int pesoPorDefecto) {
        this.alineacionPorDefecto = alineacionPorDefecto;
        this.pesoPorDefecto = pesoPorDefecto;
    }

    public Alineacion alineacionPorDefecto() {
        return alineacionPorDefecto;
    }

    public int pesoPorDefecto() {
        return pesoPorDefecto;
    }
}
