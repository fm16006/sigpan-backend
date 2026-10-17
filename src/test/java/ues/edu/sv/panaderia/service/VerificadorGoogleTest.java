package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.config.SeguridadProperties;
import ues.edu.sv.panaderia.excepcion.NoAutenticadoException;
import ues.edu.sv.panaderia.excepcion.ServicioNoDisponibleException;

import static org.junit.jupiter.api.Assertions.assertThrows;

class VerificadorGoogleTest {

    private VerificadorGoogle verificador(String clientId) {
        SeguridadProperties propiedades = new SeguridadProperties();
        propiedades.setGoogleClientId(clientId);
        return new VerificadorGoogle(propiedades);
    }

    @Test
    @DisplayName("sin client id configurado responde servicio no disponible")
    void sinConfiguracion() {
        assertThrows(ServicioNoDisponibleException.class, () -> verificador("").verificar("token"));
    }

    @Test
    @DisplayName("una credencial que no es un JWT se rechaza")
    void credencialMalformada() {
        assertThrows(NoAutenticadoException.class,
                () -> verificador("cliente.apps.googleusercontent.com").verificar("no-es-un-jwt"));
    }
}
