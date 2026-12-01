package cm.uy1.campusconnect.course.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cm.uy1.campusconnect.course.domain.RosterEntry;
import cm.uy1.campusconnect.course.messaging.EnrollmentEventMessage;
import cm.uy1.campusconnect.course.repository.CourseRepository;
import cm.uy1.campusconnect.course.repository.RosterRepository;

/**
 * Tient a jour la liste des inscrits a partir des evenements de l'Enrollment Service.
 * Traitement idempotent : un message rejoue ne cree ni doublon ni incoherence.
 */
@Service
public class RosterService {

    private static final Logger log = LoggerFactory.getLogger(RosterService.class);

    private final RosterRepository roster;
    private final CourseRepository courses;

    public RosterService(RosterRepository roster, CourseRepository courses) {
        this.roster = roster;
        this.courses = courses;
    }

    @Transactional
    public void onEnrollmentCreated(EnrollmentEventMessage event) {
        if (!courses.existsById(event.courseId())) {
            log.warn("Inscription {} ignoree : cours {} inconnu", event.enrollmentId(), event.courseId());
            return;
        }
        RosterEntry entry = roster.findByCourseIdAndStudentId(event.courseId(), event.studentId())
                .orElseGet(() -> new RosterEntry(event.courseId(), event.studentId()));
        entry.enroll(event.enrollmentId(), event.matricule(), event.studentName(), event.occurredAt());
        roster.save(entry);
    }

    @Transactional
    public void onEnrollmentCancelled(EnrollmentEventMessage event) {
        roster.findByCourseIdAndStudentId(event.courseId(), event.studentId())
                // Une annulation tardive d'une ancienne inscription ne desinscrit pas l'inscription courante
                .filter(entry -> event.enrollmentId().equals(entry.getEnrollmentId()))
                .ifPresent(entry -> {
                    entry.cancel(event.occurredAt());
                    roster.save(entry);
                });
    }
}
