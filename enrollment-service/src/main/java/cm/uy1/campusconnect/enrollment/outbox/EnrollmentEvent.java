package cm.uy1.campusconnect.enrollment.outbox;

import java.time.Instant;
import java.util.UUID;

import cm.uy1.campusconnect.enrollment.domain.Enrollment;

/**
 * Corps des evenements enrollment.created et enrollment.cancelled (exchange topic campus.events).
 * Consommateurs : Course Service (liste des inscrits) et Notification Service (email, SMS, WhatsApp).
 */
public record EnrollmentEvent(
        UUID enrollmentId,
        UUID studentId,
        String matricule,
        String studentName,
        String studentEmail,
        UUID courseId,
        String courseCode,
        String courseTitle,
        Instant occurredAt) {

    public static final String CREATED = "enrollment.created";
    public static final String CANCELLED = "enrollment.cancelled";

    public static EnrollmentEvent of(Enrollment e, Instant occurredAt) {
        return new EnrollmentEvent(e.getId(), e.getStudentId(), e.getMatricule(), e.getStudentName(),
                e.getStudentEmail(), e.getCourseId(), e.getCourseCode(), e.getCourseTitle(), occurredAt);
    }
}
