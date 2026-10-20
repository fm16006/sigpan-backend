package ues.edu.sv.panaderia.config;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Optional;

/** Id del usuario autenticado por JWT en el hilo actual; vacío en procesos del sistema (sin sesión). */
public final class UsuarioActual {

    private UsuarioActual() {
    }

    public static Optional<Integer> id() {

        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null || !autenticacion.isAuthenticated() || !(autenticacion.getPrincipal() instanceof Jwt jwt)) {
            return Optional.empty();
        }
        try {
            return Optional.of(Math.toIntExact(Long.parseLong(jwt.getSubject())));
        } catch (NumberFormatException | ArithmeticException e) {
            return Optional.empty();
        }
    }
}
