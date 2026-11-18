package org.cursillo.inscripciones.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Acceso al usuario autenticado de la petición actual (cargado por JwtAuthenticationFilter).
 */
@Component
public class UsuarioActual {

    /** Id del usuario logueado (claim del JWT), o null si no hay autenticación. */
    public Integer id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
            return user.id();
        }
        return null;
    }

    public boolean tieneRol(String rol) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;
        String autoridad = "ROLE_" + rol;
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(autoridad::equals);
    }

    /**
     * true si el usuario actúa como alumno: tiene rol ALUMNO y NO tiene SECRETARIA.
     * (Un usuario puede tener roles adicionales; la secretaria siempre ve todo.)
     */
    public boolean esSoloAlumno() {
        return tieneRol("ALUMNO") && !tieneRol("SECRETARIA");
    }

    /** true si el alumno logueado es el dueño de la inscripción (idAlumno). */
    public boolean esDuenho(Integer idAlumno) {
        Integer id = id();
        return id != null && id.equals(idAlumno);
    }
}
