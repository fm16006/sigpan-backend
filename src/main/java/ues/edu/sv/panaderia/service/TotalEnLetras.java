package ues.edu.sv.panaderia.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * HU-36: "totalLetras" del resumen del DTE. Formato usual en los comprobantes: la parte entera en letras
 * mayusculas y los centavos como fraccion, "DOCE 50/100 DÓLARES". Con un dolar exacto va "UN 00/100 DÓLAR".
 */
public final class TotalEnLetras {

    private static final String[] UNIDADES = {"", "UN", "DOS", "TRES", "CUATRO", "CINCO", "SEIS", "SIETE", "OCHO",
            "NUEVE", "DIEZ", "ONCE", "DOCE", "TRECE", "CATORCE", "QUINCE", "DIECISÉIS", "DIECISIETE", "DIECIOCHO",
            "DIECINUEVE", "VEINTE", "VEINTIÚN", "VEINTIDÓS", "VEINTITRÉS", "VEINTICUATRO", "VEINTICINCO",
            "VEINTISÉIS", "VEINTISIETE", "VEINTIOCHO", "VEINTINUEVE"};

    private static final String[] DECENAS = {"", "", "", "TREINTA", "CUARENTA", "CINCUENTA", "SESENTA", "SETENTA",
            "OCHENTA", "NOVENTA"};

    private static final String[] CENTENAS = {"", "CIENTO", "DOSCIENTOS", "TRESCIENTOS", "CUATROCIENTOS",
            "QUINIENTOS", "SEISCIENTOS", "SETECIENTOS", "OCHOCIENTOS", "NOVECIENTOS"};

    private TotalEnLetras() {
    }

    /** Nulo si no hay total. Los negativos no existen en una venta: se toma el valor absoluto. */
    public static String de(BigDecimal total) {

        if (total == null) {
            return null;
        }
        BigDecimal redondeado = total.abs().setScale(2, RoundingMode.HALF_UP);
        long enteros = redondeado.longValue();
        int centavos = redondeado.remainder(BigDecimal.ONE).movePointRight(2).intValue();

        return "%s %02d/100 %s".formatted(enLetras(enteros), centavos, enteros == 1 ? "DÓLAR" : "DÓLARES");
    }

    /** Numero entero en letras, con apocope ("UN", "VEINTIÚN") porque siempre precede a "dólares". */
    static String enLetras(long numero) {

        if (numero == 0) {
            return "CERO";
        }
        StringBuilder texto = new StringBuilder();
        long millones = numero / 1_000_000;
        long miles = (numero / 1_000) % 1_000;
        int resto = (int) (numero % 1_000);

        if (millones > 0) {
            texto.append(millones == 1 ? "UN MILLÓN" : enLetras(millones) + " MILLONES");
        }
        if (miles > 0) {
            agregar(texto, miles == 1 ? "MIL" : centenas((int) miles) + " MIL");
        }
        if (resto > 0) {
            agregar(texto, centenas(resto));
        }
        return texto.toString();
    }

    private static String centenas(int numero) {

        if (numero == 100) {
            return "CIEN";
        }
        String centena = CENTENAS[numero / 100];
        int decenas = numero % 100;
        if (decenas == 0) {
            return centena;
        }
        String resto = decenas < 30 ? UNIDADES[decenas]
                : DECENAS[decenas / 10] + (decenas % 10 == 0 ? "" : " Y " + UNIDADES[decenas % 10]);
        return centena.isEmpty() ? resto : centena + " " + resto;
    }

    private static void agregar(StringBuilder texto, String parte) {

        if (!texto.isEmpty()) {
            texto.append(' ');
        }
        texto.append(parte);
    }
}
