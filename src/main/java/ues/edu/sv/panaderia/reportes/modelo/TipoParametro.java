package ues.edu.sv.panaderia.reportes.modelo;

/** Tipos de parametro que un reporte puede pedir. El formulario del cliente se arma segun este tipo. */
public enum TipoParametro {
    /** Una fecha (AAAA-MM-DD). */
    FECHA,
    /** Dos fechas: {@code clave} es la inicial y {@code claveHasta} la final. */
    RANGO_FECHAS,
    ENTERO,
    /** Una opcion de {@code opciones}. */
    LISTA,
    BOOLEANO
}
