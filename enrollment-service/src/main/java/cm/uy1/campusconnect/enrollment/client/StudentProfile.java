package cm.uy1.campusconnect.enrollment.client;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Champs du dossier etudiant (Student Service) dont l'Enrollment Service a besoin.
 * Fixes par le contrat Pact contracts/pacts/enrollment-service-student-service.json.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record StudentProfile(
        UUID id,
        UUID userId,
        String matricule,
        String firstName,
        String lastName,
        String email,
        String status) {

    public boolean isActive() {
        return "ACTIVE".equals(status);
    }

    public String fullName() {
        return (firstName + " " + lastName).trim();
    }
}
