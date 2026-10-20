package ues.edu.sv.panaderia.reportes;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/** Limites del motor de reportes (app.reportes.*). */
@Getter
@Setter
@Validated
@Component
@ConfigurationProperties(prefix = "app.reportes")
public class ReportesProperties {

    /** Dias maximos que puede abarcar un rango de fechas (ambos extremos incluidos). */
    @Min(1)
    private int diasMaximosRango = 366;

    /** Filas maximas que se exportan a PDF o a hoja de calculo. */
    @Min(1)
    private int filasMaximasExportacion = 50_000;

    /** Filas maximas por pagina en la vista en pantalla. */
    @Min(1)
    private int tamanoMaximoPagina = 500;

    @Min(1)
    private int tamanoPaginaPorDefecto = 50;
}
