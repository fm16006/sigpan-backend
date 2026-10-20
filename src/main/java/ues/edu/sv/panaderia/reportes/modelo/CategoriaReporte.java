package ues.edu.sv.panaderia.reportes.modelo;

/** Las cuatro categorias del catalogo de la vision (16.2). */
public enum CategoriaReporte {
    GENERAL("Generales"),
    ESPECIFICO("Específicos"),
    DETALLADO("Detallados"),
    SUMARIZADO("Sumarizados");

    private final String titulo;

    CategoriaReporte(String titulo) {
        this.titulo = titulo;
    }

    public String titulo() {
        return titulo;
    }
}
