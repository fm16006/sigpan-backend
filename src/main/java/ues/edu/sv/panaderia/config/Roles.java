package ues.edu.sv.panaderia.config;

import java.util.List;

public final class Roles {

    public static final String ADMINISTRADOR = "ADMINISTRADOR";
    public static final String JEFE_PRODUCCION = "JEFE_PRODUCCION";
    public static final String BODEGUERO = "BODEGUERO";
    public static final String CAJERO = "CAJERO";
    public static final String DESPACHADOR = "DESPACHADOR";
    public static final String CLIENTE = "CLIENTE";
    /** Contador o auditor: solo lectura de reportes y bitacora. */
    public static final String AUDITOR = "AUDITOR";

    public static final List<String> BASE =
            List.of(ADMINISTRADOR, JEFE_PRODUCCION, BODEGUERO, CAJERO, DESPACHADOR, CLIENTE, AUDITOR);

    /**
     * Roles que ven costos y margenes (HU-03: el cajero nunca los ve). Son los que ya leen costos en compras,
     * kardex y reportes; el catalogo es publico y no los lleva.
     */
    public static final List<String> CON_COSTOS = List.of(ADMINISTRADOR, JEFE_PRODUCCION, BODEGUERO, AUDITOR);

    private Roles() {
    }
}
