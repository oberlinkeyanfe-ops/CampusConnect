package cm.uy1.campusconnect.student.messaging;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Vue consommateur de l'evenement user.registered emis par auth-service.
 * Les champs inconnus sont ignores pour tolerer l'ajout de nouvelles proprietes cote producteur.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UserRegisteredMessage(
        UUID userId,
        String email,
        String firstName,
        String lastName,
        String role,
        Instant occurredAt) {

    public boolean isStudent() {
        return "STUDENT".equals(role);
    }
}
