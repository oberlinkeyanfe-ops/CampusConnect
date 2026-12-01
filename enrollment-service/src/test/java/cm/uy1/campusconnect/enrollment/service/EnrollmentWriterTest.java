package cm.uy1.campusconnect.enrollment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import cm.uy1.campusconnect.enrollment.client.CourseInfo;
import cm.uy1.campusconnect.enrollment.client.StudentProfile;
import cm.uy1.campusconnect.enrollment.domain.Enrollment;
import cm.uy1.campusconnect.enrollment.domain.EnrollmentStatus;
import cm.uy1.campusconnect.enrollment.exception.ApiException;
import cm.uy1.campusconnect.enrollment.outbox.EnrollmentEvent;
import cm.uy1.campusconnect.enrollment.outbox.OutboxService;
import cm.uy1.campusconnect.enrollment.repository.CourseSeatsRepository;
import cm.uy1.campusconnect.enrollment.repository.EnrollmentRepository;

@ExtendWith(MockitoExtension.class)
class EnrollmentWriterTest {

    static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    static final CourseInfo COURSE = new CourseInfo(UUID.randomUUID(), "GL-DEVOPS", "DevOps", 3, "ACTIVE");

    @Mock
    private EnrollmentRepository enrollments;
    @Mock
    private CourseSeatsRepository seats;
    @Mock
    private OutboxService outbox;

    private EnrollmentWriter writer;
    private UUID studentId;
    private StudentProfile student;

    @BeforeEach
    void setUp() {
        writer = new EnrollmentWriter(enrollments, seats, outbox, Clock.fixed(NOW, ZoneOffset.UTC));
        studentId = UUID.randomUUID();
        student = new StudentProfile(UUID.randomUUID(), studentId, "26CC00004", "Daniel", "Tchoupo",
                "daniel@uy1.cm", "ACTIVE");
    }

    @Test
    void rejectsStudentWhenCourseIsFull() {
        when(enrollments.findByStudentIdAndCourseId(studentId, COURSE.id())).thenReturn(Optional.empty());
        when(seats.tryReserve(COURSE.id())).thenReturn(0);

        assertThatThrownBy(() -> writer.enroll(studentId, student, COURSE, studentId))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> {
                    assertThat(((ApiException) e).getCode()).isEqualTo("COURSE_FULL");
                    assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
                })
                .hasMessageContaining("GL-DEVOPS");
        verify(seats).upsertCapacity(COURSE.id(), 3);
        verify(enrollments, never()).saveAndFlush(any());
        verify(outbox, never()).save(any(), anyString(), any());
    }

    @Test
    void enrollsWhenSeatIsAvailableAndRecordsEvent() {
        when(enrollments.findByStudentIdAndCourseId(studentId, COURSE.id())).thenReturn(Optional.empty());
        when(seats.tryReserve(COURSE.id())).thenReturn(1);
        when(enrollments.saveAndFlush(any(Enrollment.class))).thenAnswer(i -> i.getArgument(0));

        Enrollment enrollment = writer.enroll(studentId, student, COURSE, studentId);

        assertThat(enrollment.getStatus()).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(enrollment.getCourseCode()).isEqualTo("GL-DEVOPS");
        assertThat(enrollment.getMatricule()).isEqualTo("26CC00004");
        assertThat(enrollment.getStudentName()).isEqualTo("Daniel Tchoupo");
        assertThat(enrollment.getStudentEmail()).isEqualTo("daniel@uy1.cm");
        assertThat(enrollment.getEnrolledAt()).isEqualTo(NOW);
        assertThat(enrollment.getEnrolledBy()).isEqualTo(studentId);

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(outbox).save(eq(enrollment.getId()), eq(EnrollmentEvent.CREATED), payload.capture());
        EnrollmentEvent event = (EnrollmentEvent) payload.getValue();
        assertThat(event.courseId()).isEqualTo(COURSE.id());
        assertThat(event.studentEmail()).isEqualTo("daniel@uy1.cm");
        assertThat(event.occurredAt()).isEqualTo(NOW);
    }

    @Test
    void rejectsDuplicateEnrollmentBeforeTakingASeat() {
        Enrollment active = new Enrollment(studentId, COURSE.id());
        active.activate("GL-DEVOPS", "DevOps", "26CC00004", "Daniel", null, studentId, NOW);
        when(enrollments.findByStudentIdAndCourseId(studentId, COURSE.id())).thenReturn(Optional.of(active));

        assertThatThrownBy(() -> writer.enroll(studentId, student, COURSE, studentId))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("ALREADY_ENROLLED");
        verify(seats, never()).tryReserve(any());
    }

    @Test
    void reEnrollmentAfterCancellationReusesTheRecord() {
        Enrollment cancelled = new Enrollment(studentId, COURSE.id());
        cancelled.activate("GL-DEVOPS", "DevOps", "26CC00004", "Daniel", null, studentId, NOW.minusSeconds(3600));
        cancelled.cancel(studentId, NOW.minusSeconds(60));
        when(enrollments.findByStudentIdAndCourseId(studentId, COURSE.id())).thenReturn(Optional.of(cancelled));
        when(seats.tryReserve(COURSE.id())).thenReturn(1);
        when(enrollments.saveAndFlush(cancelled)).thenReturn(cancelled);

        Enrollment result = writer.enroll(studentId, student, COURSE, studentId);

        assertThat(result.getId()).isEqualTo(cancelled.getId());
        assertThat(result.isActive()).isTrue();
        assertThat(result.getCancelledAt()).isNull();
        assertThat(result.getEnrolledAt()).isEqualTo(NOW);
    }

    @Test
    void studentCancelsOwnEnrollmentAndFreesTheSeat() {
        Enrollment enrollment = new Enrollment(studentId, COURSE.id());
        enrollment.activate("GL-DEVOPS", "DevOps", "26CC00004", "Daniel", null, studentId, NOW);
        when(enrollments.findById(enrollment.getId())).thenReturn(Optional.of(enrollment));

        Enrollment cancelled = writer.cancel(enrollment.getId(), studentId, false);

        assertThat(cancelled.getStatus()).isEqualTo(EnrollmentStatus.CANCELLED);
        assertThat(cancelled.getCancelledBy()).isEqualTo(studentId);
        assertThat(cancelled.getCancelledAt()).isEqualTo(NOW);
        verify(seats).release(COURSE.id());
        verify(outbox).save(eq(enrollment.getId()), eq(EnrollmentEvent.CANCELLED), any(EnrollmentEvent.class));
    }

    @Test
    void anotherStudentCannotCancelButAdminCan() {
        Enrollment enrollment = new Enrollment(studentId, COURSE.id());
        enrollment.activate("GL-DEVOPS", "DevOps", "26CC00004", "Daniel", null, studentId, NOW);
        when(enrollments.findById(enrollment.getId())).thenReturn(Optional.of(enrollment));

        assertThatThrownBy(() -> writer.cancel(enrollment.getId(), UUID.randomUUID(), false))
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
        verify(seats, never()).release(any());

        UUID admin = UUID.randomUUID();
        assertThat(writer.cancel(enrollment.getId(), admin, true).getCancelledBy()).isEqualTo(admin);
    }

    @Test
    void cancellingTwiceOrUnknownEnrollmentFails() {
        Enrollment enrollment = new Enrollment(studentId, COURSE.id());
        enrollment.activate("GL-DEVOPS", "DevOps", "26CC00004", "Daniel", null, studentId, NOW);
        enrollment.cancel(studentId, NOW);
        UUID unknown = UUID.randomUUID();
        when(enrollments.findById(enrollment.getId())).thenReturn(Optional.of(enrollment));
        when(enrollments.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> writer.cancel(enrollment.getId(), studentId, false))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("ALREADY_CANCELLED");
        assertThatThrownBy(() -> writer.cancel(unknown, studentId, true))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("ENROLLMENT_NOT_FOUND");
        verify(seats, never()).release(any());
    }
}
