package ues.edu.sv.panaderia.reportes;

import ues.edu.sv.panaderia.reportes.modelo.DatosReporte;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametrosReporte;

/**
 * Un reporte registrado en el motor. Cada implementacion (un bean de Spring) declara su contrato y una
 * unica consulta; el motor se ocupa de validar los parametros, autorizar y producir pantalla, PDF y XLSX.
 */
public interface Reporte {

    /** Codigo del reporte (RG-01...). Es fijo: no consulta la base. */
    String codigo();

    /** Contrato vigente. Puede consultar la base (p. ej. las sucursales como opciones de un parametro). */
    DefinicionReporte definicion();

    /** La unica consulta del reporte. Recibe los parametros ya validados. */
    DatosReporte consultar(ParametrosReporte parametros);
}
