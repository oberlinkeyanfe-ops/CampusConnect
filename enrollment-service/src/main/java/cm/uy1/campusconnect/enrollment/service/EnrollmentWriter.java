package cm.uy1.campusconnect.enrollment.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import cm.uy1.campusconnect.enrollment.client.CourseInfo;
import cm.uy1.campusconnect.enrollment.client.StudentProfile;
import cm.uy1.campusconnect.enrollment.domain.Enrollment;
import cm.uy1.campusconnect.enrollment.exception.ApiException;
import cm.uy1.campusconnect.enrollment.outbox.EnrollmentEvent;
import cm.uy1.campusconnect.enrollment.outbox.OutboxService;
import cm.uy1.campusconnect.enrollment.repository.CourseSeatsRepository;
import cm.uy1.campusconnect.enrollment.repository.EnrollmentRepository;

/**
 * Partie transactionnelle de l'inscription : reservation de la place, enregistrement de
 * l'inscription et de son evenement, tout ou rien. Les appels REST sont faits avant, hors transaction,
 * pour ne pas garder de connexion a la base pendant un appel reseau.
 */
@Component
public class EnrollmentWriter {

    private final EnrollmentRepository enrollments;
    private final CourseSeatsRepository seats;
    private final OutboxService outbox;
    private final Clock clock;

    public EnrollmentWriter(EnrollmentRepository enrollments, CourseSeatsRepository seats, OutboxService outbox,
                            Clock clock) {
        this.enrollments = enrollments;
        this.seats = seats;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional
    public Enrollment enroll(UUID studentId, StudentProfile student, CourseInfo course, UUID enrolledBy) {
        seats.upsertCapacity(course.id(), course.capacity());

        Optional<Enrollment> existing = enrollments.findByStudentIdAndCourseId(studentId, course.id());
        if (existing.map(Enrollment::isActive).orElse(false)) {
            throw ApiException.alreadyEnrolled();
        }
        // Regle centrale : pas de place, pas d'inscription (requete atomique, sans survente)
        if (seats.tryReserve(course.id()) == 0) {
            throw ApiException.courseFull(course.code());
        }

        Instant now = clock.instant();
        Enrollment enrollment = existing.orElseGet(() -> new Enrollment(studentId, course.id()));
        enrollment.activate(course.code(), course.title(), student.matricule(), student.fullName(), student.email(),
                enrolledBy, now);
        Enrollment saved = enrollments.saveAndFlush(enrollment);
        outbox.save(saved.getId(), EnrollmentEvent.CREATED, EnrollmentEvent.of(saved, now));
        return saved;
    }

    @Transactional
    public Enrollment cancel(UUID enrollmentId, UUID userId, boolean admin) {
        Enrollment enrollment = enrollments.findById(enrollmentId).orElseThrow(ApiException::enrollmentNotFound);
        if (!admin && !enrollment.belongsTo(userId)) {
            throw ApiException.forbidden();
        }
        if (!enrollment.isActive()) {
            throw ApiException.alreadyCancelled();
        }
        Instant now = clock.instant();
        enrollment.cancel(userId, now);
        seats.release(enrollment.getCourseId());
        enrollments.saveAndFlush(enrollment);
        outbox.save(enrollment.getId(), EnrollmentEvent.CANCELLED, EnrollmentEvent.of(enrollment, now));
        return enrollment;
    }
}
