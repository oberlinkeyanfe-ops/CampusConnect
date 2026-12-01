package cm.uy1.campusconnect.enrollment.client;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Champs d'un cours (Course Service) dont l'Enrollment Service a besoin.
 * Fixes par le contrat Pact contracts/pacts/enrollment-service-course-service.json.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CourseInfo(
        UUID id,
        String code,
        String title,
        int capacity,
        String status) {

    public boolean isOpen() {
        return "ACTIVE".equals(status);
    }
}
