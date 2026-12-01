package cm.uy1.campusconnect.enrollment.web.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;

import cm.uy1.campusconnect.enrollment.domain.Enrollment;
import cm.uy1.campusconnect.enrollment.domain.EnrollmentStatus;
import jakarta.validation.constraints.NotNull;

public final class EnrollmentDtos {

    private EnrollmentDtos() {
    }

    /** studentId (identifiant du compte de l'etudiant) : obligatoire pour la scolarite, ignore pour l'etudiant. */
    public record CreateEnrollmentRequest(@NotNull UUID courseId, UUID studentId) {
    }

    public record EnrollmentResponse(
            UUID id,
            UUID studentId,
            String matricule,
            String studentName,
            UUID courseId,
            String courseCode,
            String courseTitle,
            EnrollmentStatus status,
            Instant enrolledAt,
            Instant cancelledAt) {

        public static EnrollmentResponse from(Enrollment e) {
            return new EnrollmentResponse(e.getId(), e.getStudentId(), e.getMatricule(), e.getStudentName(),
                    e.getCourseId(), e.getCourseCode(), e.getCourseTitle(), e.getStatus(), e.getEnrolledAt(),
                    e.getCancelledAt());
        }
    }

    public record AvailabilityResponse(
            UUID courseId,
            String courseCode,
            int capacity,
            long enrolled,
            long remaining,
            boolean full) {
    }

    public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

        public static <T> PageResponse<T> of(Page<T> page) {
            return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                    page.getTotalElements(), page.getTotalPages());
        }
    }
}
