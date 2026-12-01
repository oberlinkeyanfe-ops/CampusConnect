package cm.uy1.campusconnect.course.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

import cm.uy1.campusconnect.course.config.MessagingProperties;
import cm.uy1.campusconnect.course.domain.RosterEntry;
import cm.uy1.campusconnect.course.messaging.EnrollmentEventListener;
import cm.uy1.campusconnect.course.messaging.EnrollmentEventMessage;
import cm.uy1.campusconnect.course.repository.CourseRepository;
import cm.uy1.campusconnect.course.repository.RosterRepository;

@ExtendWith(MockitoExtension.class)
class RosterServiceTest {

    static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    @Mock
    private RosterRepository roster;
    @Mock
    private CourseRepository courses;
    @InjectMocks
    private RosterService service;

    private static EnrollmentEventMessage event(UUID enrollmentId, UUID courseId, UUID studentId) {
        return new EnrollmentEventMessage(enrollmentId, studentId, "26CC00004", "Daniel Tchoupo",
                "daniel@uy1.cm", courseId, "INF4057", "Architecture", NOW);
    }

    @Test
    void enrollmentCreatesRosterEntry() {
        UUID course = UUID.randomUUID();
        UUID student = UUID.randomUUID();
        when(courses.existsById(course)).thenReturn(true);
        when(roster.findByCourseIdAndStudentId(course, student)).thenReturn(Optional.empty());

        service.onEnrollmentCreated(event(UUID.randomUUID(), course, student));

        ArgumentCaptor<RosterEntry> saved = ArgumentCaptor.forClass(RosterEntry.class);
        verify(roster).save(saved.capture());
        assertThat(saved.getValue().isActive()).isTrue();
        assertThat(saved.getValue().getMatricule()).isEqualTo("26CC00004");
        assertThat(saved.getValue().getStudentName()).isEqualTo("Daniel Tchoupo");
        assertThat(saved.getValue().getEnrolledAt()).isEqualTo(NOW);
    }

    @Test
    void reEnrollmentReactivatesExistingEntry() {
        UUID course = UUID.randomUUID();
        UUID student = UUID.randomUUID();
        RosterEntry existing = new RosterEntry(course, student);
        existing.enroll(UUID.randomUUID(), "26CC00004", "Daniel", NOW);
        existing.cancel(NOW);
        UUID newEnrollment = UUID.randomUUID();
        when(courses.existsById(course)).thenReturn(true);
        when(roster.findByCourseIdAndStudentId(course, student)).thenReturn(Optional.of(existing));

        service.onEnrollmentCreated(event(newEnrollment, course, student));

        assertThat(existing.isActive()).isTrue();
        assertThat(existing.getEnrollmentId()).isEqualTo(newEnrollment);
    }

    @Test
    void enrollmentInUnknownCourseIsIgnored() {
        UUID course = UUID.randomUUID();
        when(courses.existsById(course)).thenReturn(false);

        service.onEnrollmentCreated(event(UUID.randomUUID(), course, UUID.randomUUID()));

        verify(roster, never()).save(any());
    }

    @Test
    void cancellationDeactivatesMatchingEnrollmentOnly() {
        UUID course = UUID.randomUUID();
        UUID student = UUID.randomUUID();
        UUID current = UUID.randomUUID();
        RosterEntry entry = new RosterEntry(course, student);
        entry.enroll(current, "26CC00004", "Daniel", NOW);
        when(roster.findByCourseIdAndStudentId(course, student)).thenReturn(Optional.of(entry));

        // Annulation d'une ancienne inscription, recue en retard : sans effet
        service.onEnrollmentCancelled(event(UUID.randomUUID(), course, student));
        assertThat(entry.isActive()).isTrue();

        service.onEnrollmentCancelled(event(current, course, student));
        assertThat(entry.isActive()).isFalse();
        verify(roster).save(entry);
    }

    @Test
    void listenerRoutesEventsByRoutingKey() {
        RosterService rosterService = mock(RosterService.class);
        EnrollmentEventListener listener = new EnrollmentEventListener(rosterService,
                new MessagingProperties("campus.events",
                        new MessagingProperties.RoutingKeys("enrollment.created", "enrollment.cancelled")));
        EnrollmentEventMessage message = event(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());

        listener.onEvent(message, "enrollment.created");
        verify(rosterService).onEnrollmentCreated(message);

        listener.onEvent(message, "enrollment.cancelled");
        verify(rosterService).onEnrollmentCancelled(message);
    }

    @Test
    void listenerRejectsIncompleteEventsAndIgnoresOthers() {
        RosterService rosterService = mock(RosterService.class);
        EnrollmentEventListener listener = new EnrollmentEventListener(rosterService,
                new MessagingProperties("campus.events",
                        new MessagingProperties.RoutingKeys("enrollment.created", "enrollment.cancelled")));

        assertThatThrownBy(() -> listener.onEvent(event(null, UUID.randomUUID(), UUID.randomUUID()), "enrollment.created"))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        listener.onEvent(event(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()), "payment.done");
        verifyNoInteractions(rosterService);
    }
}
