package ues.edu.sv.panaderia.service;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import ues.edu.sv.panaderia.config.SeguridadProperties;
import ues.edu.sv.panaderia.excepcion.NoAutenticadoException;
import ues.edu.sv.panaderia.excepcion.ServicioNoDisponibleException;

import java.util.Collection;
import java.util.Set;

@Component
public class VerificadorGoogle {

    private static final String CERTIFICADOS = "https://www.googleapis.com/oauth2/v3/certs";
    private static final Set<String> EMISORES = Set.of("accounts.google.com", "https://accounts.google.com");

    private final String clientId;
    private final JwtDecoder decodificador;

    public VerificadorGoogle(SeguridadProperties propiedades) {

        this.clientId = propiedades.getGoogleClientId();

        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(CERTIFICADOS).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                new JwtClaimValidator<Object>(JwtClaimNames.ISS,
                        emisor -> emisor != null && EMISORES.contains(emisor.toString())),
                new JwtClaimValidator<Object>(JwtClaimNames.AUD,
                        audiencia -> audiencia instanceof Collection<?> lista && lista.contains(clientId))
        ));
        this.decodificador = decoder;
    }

    public Jwt verificar(String credencial) {

        if (!StringUtils.hasText(clientId)) {
            throw new ServicioNoDisponibleException("El inicio de sesion con Google no esta configurado.");
        }

        try {
            return decodificador.decode(credencial);
        } catch (JwtException ex) {
            throw new NoAutenticadoException("No se pudo validar la cuenta de Google.");
        }
    }
}
