package cm.uy1.campusconnect.enrollment.security;

import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;

/** Utilisateur connecte, tel que decrit par le jeton de l'Auth Service. */
public record CurrentUser(UUID id, String role, String name) {

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(UUID.fromString(jwt.getSubject()), jwt.getClaimAsString("role"),
                jwt.getClaimAsString("name"));
    }

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public boolean isStaff() {
        return isAdmin() || "LECTURER".equals(role);
    }
}
