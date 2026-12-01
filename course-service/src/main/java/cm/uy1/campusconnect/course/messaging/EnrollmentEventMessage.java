package cm.uy1.campusconnect.course.messaging;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Evenements enrollment.created et enrollment.cancelled publies par l'Enrollment Service
 * sur l'exchange campus.events. Les champs inconnus sont ignores (evolution compatible du contrat).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EnrollmentEventMessage(
        UUID enrollmentId,
        UUID studentId,
        String matricule,
        String studentName,
        String studentEmail,
        UUID courseId,
        String courseCode,
        String courseTitle,
        Instant occurredAt) {
}
