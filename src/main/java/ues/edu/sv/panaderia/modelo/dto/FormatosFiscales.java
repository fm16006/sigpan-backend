package ues.edu.sv.panaderia.modelo.dto;

import java.util.regex.Pattern;

/**
 * Formatos fiscales salvadorenos. Se usan como constantes en las anotaciones de
 * validacion y tambien se pueden probar solas.
 *
 * <p>NIT: 14 digitos con guiones (0000-000000-000-0). Tambien se acepta el NIT de
 * persona natural, que es el DUI (8 digitos, guion y digito verificador), porque una
 * panaderia puede estar registrada a nombre de una persona natural.
 *
 * <p>NRC: 1 a 7 digitos, guion y un digito verificador (nnnnnn-n).
 */
public final class FormatosFiscales {

    public static final String NIT_REGEX = "^(\\d{4}-\\d{6}-\\d{3}-\\d|\\d{8}-\\d)$";
    public static final String NRC_REGEX = "^\\d{1,7}-\\d$";
    public static final String TELEFONO_REGEX = "^[0-9+()\\- ]{8,20}$";

    private static final Pattern NIT = Pattern.compile(NIT_REGEX);
    private static final Pattern NRC = Pattern.compile(NRC_REGEX);

    private FormatosFiscales() {
    }

    public static boolean nitValido(String nit) {
        return nit != null && NIT.matcher(nit).matches();
    }

    public static boolean nrcValido(String nrc) {
        return nrc != null && NRC.matcher(nrc).matches();
    }
}
