package ues.edu.sv.panaderia.config;

/** HU-64: a que productos alcanza una promocion. */
public enum AlcancePromocion {
    /** Todos los productos del catalogo, tambien los que se agreguen despues. */
    TODOS,
    /** Los productos de las categorias elegidas, tambien los que se agreguen despues a ellas. */
    CATEGORIAS,
    /** Solo los productos elegidos uno a uno. */
    PRODUCTOS
}
