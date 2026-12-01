package cm.uy1.campusconnect.enrollment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;

import cm.uy1.campusconnect.enrollment.client.CourseClient;
import cm.uy1.campusconnect.enrollment.client.CourseInfo;
import cm.uy1.campusconnect.enrollment.client.StudentClient;
import cm.uy1.campusconnect.enrollment.client.StudentProfile;
import cm.uy1.campusconnect.enrollment.domain.Enrollment;
import cm.uy1.campusconnect.enrollment.domain.EnrollmentStatus;
import cm.uy1.campusconnect.enrollment.exception.ApiException;
import cm.uy1.campusconnect.enrollment.repository.EnrollmentRepository;
import cm.uy1.campusconnect.enrollment.security.CurrentUser;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.AvailabilityResponse;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.CreateEnrollmentRequest;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.EnrollmentResponse;

@ExtendWith(MockitoExtension.class)
class EnrollmentServiceTest {

    static final String TOKEN = "jeton";
    static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    @Mock
    private StudentClient studentClient;
    @Mock
    private CourseClient courseClient;
    @Mock
    private EnrollmentWriter writer;
    @Mock
    private EnrollmentRepository enrollments;
    @InjectMocks
    private EnrollmentService service;

    private static StudentProfile profile(UUID userId, String status) {
        return new StudentProfile(UUID.randomUUID(), userId, "26CC00004", "Daniel", "Tchoupo", "d@uy1.cm", status);
    }

    private static CourseInfo course(UUID id, String status) {
        return new CourseInfo(id, "INF4057", "Architecture", 120, status);
    }

    private static Enrollment enrollment(UUID studentId, UUID courseId) {
        Enrollment e = new Enrollment(studentId, courseId);
        e.activate("INF4057", "Architecture", "26CC00004", "Daniel Tchoupo", "d@uy1.cm", studentId, NOW);
        return e;
    }

    @Test
    void studentEnrollsWithOwnProfile() {
        UUID me = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        StudentProfile profile = profile(me, "ACTIVE");
        CourseInfo course = course(courseId, "ACTIVE");
        when(studentClient.me(TOKEN)).thenReturn(profile);
        when(courseClient.get(courseId, TOKEN)).thenReturn(course);
        when(writer.enroll(me, profile, course, me)).thenReturn(enrollment(me, courseId));

        EnrollmentResponse response = service.enroll(new CreateEnrollmentRequest(courseId, null),
                new CurrentUser(me, "STUDENT", "Daniel"), TOKEN);

        assertThat(response.studentId()).isEqualTo(me);
        assertThat(response.courseCode()).isEqualTo("INF4057");
        assertThat(response.status()).isEqualTo(EnrollmentStatus.ACTIVE);
        verify(studentClient, never()).byUserId(any(), any());
    }

    @Test
    void adminEnrollsAStudentByAccountId() {
        UUID admin = UUID.randomUUID();
        UUID student = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        StudentProfile profile = profile(student, "ACTIVE");
        CourseInfo course = course(courseId, "ACTIVE");
        when(studentClient.byUserId(student, TOKEN)).thenReturn(profile);
        when(courseClient.get(courseId, TOKEN)).thenReturn(course);
        when(writer.enroll(student, profile, course, admin)).thenReturn(enrollment(student, courseId));

        assertThat(service.enroll(new CreateEnrollmentRequest(courseId, student),
                new CurrentUser(admin, "ADMIN", "Scolarite"), TOKEN).studentId()).isEqualTo(student);
    }

    @Test
    void adminMustNameTheStudentAndStudentCannotEnrollSomeoneElse() {
        UUID courseId = UUID.randomUUID();
        assertThatThrownBy(() -> service.enroll(new CreateEnrollmentRequest(courseId, null),
                new CurrentUser(UUID.randomUUID(), "ADMIN", "Scolarite"), TOKEN))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("STUDENT_REQUIRED");
        assertThatThrownBy(() -> service.enroll(new CreateEnrollmentRequest(courseId, UUID.randomUUID()),
                new CurrentUser(UUID.randomUUID(), "STUDENT", "Daniel"), TOKEN))
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(studentClient, courseClient, writer);

        UUID me = UUID.randomUUID();
        assertThat(EnrollmentService.resolveStudent(new CreateEnrollmentRequest(courseId, me),
                new CurrentUser(me, "STUDENT", "Daniel"))).isEqualTo(me);
    }

    @Test
    void suspendedStudentCannotEnroll() {
        UUID me = UUID.randomUUID();
        when(studentClient.me(TOKEN)).thenReturn(profile(me, "SUSPENDED"));

        assertThatThrownBy(() -> service.enroll(new CreateEnrollmentRequest(UUID.randomUUID(), null),
                new CurrentUser(me, "STUDENT", "Daniel"), TOKEN))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("SUSPENDED")
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("STUDENT_NOT_ACTIVE");
        verifyNoInteractions(courseClient, writer);
    }

    @Test
    void archivedCourseRefusesEnrollments() {
        UUID me = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        when(studentClient.me(TOKEN)).thenReturn(profile(me, "ACTIVE"));
        when(courseClient.get(courseId, TOKEN)).thenReturn(course(courseId, "ARCHIVED"));

        assertThatThrownBy(() -> service.enroll(new CreateEnrollmentRequest(courseId, null),
                new CurrentUser(me, "STUDENT", "Daniel"), TOKEN))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("COURSE_CLOSED");
        verifyNoInteractions(writer);
    }

    @Test
    void simultaneousDuplicateRequestsEndAsAlreadyEnrolled() {
        UUID me = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        when(studentClient.me(TOKEN)).thenReturn(profile(me, "ACTIVE"));
        when(courseClient.get(courseId, TOKEN)).thenReturn(course(courseId, "ACTIVE"));
        when(writer.enroll(eq(me), any(), any(), eq(me))).thenThrow(new DataIntegrityViolationException("uk"));

        assertThatThrownBy(() -> service.enroll(new CreateEnrollmentRequest(courseId, null),
                new CurrentUser(me, "STUDENT", "Daniel"), TOKEN))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("ALREADY_ENROLLED");
    }

    @Test
    void cancelDelegatesWithRole() {
        UUID me = UUID.randomUUID();
        Enrollment e = enrollment(me, UUID.randomUUID());
        e.cancel(me, NOW);
        when(writer.cancel(e.getId(), me, false)).thenReturn(e);

        assertThat(service.cancel(e.getId(), new CurrentUser(me, "STUDENT", "Daniel")).status())
                .isEqualTo(EnrollmentStatus.CANCELLED);
    }

    @Test
    void readAccessIsLimitedToOwnerAndStaff() {
        UUID owner = UUID.randomUUID();
        Enrollment e = enrollment(owner, UUID.randomUUID());
        when(enrollments.findById(e.getId())).thenReturn(Optional.of(e));
        UUID unknown = UUID.randomUUID();
        when(enrollments.findById(unknown)).thenReturn(Optional.empty());

        assertThat(service.get(e.getId(), new CurrentUser(owner, "STUDENT", "x")).id()).isEqualTo(e.getId());
        assertThat(service.get(e.getId(), new CurrentUser(UUID.randomUUID(), "LECTURER", "x")).id()).isEqualTo(e.getId());
        assertThatThrownBy(() -> service.get(e.getId(), new CurrentUser(UUID.randomUUID(), "STUDENT", "x")))
                .extracting(ex -> ((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThatThrownBy(() -> service.get(unknown, new CurrentUser(owner, "ADMIN", "x")))
                .extracting(ex -> ((ApiException) ex).getCode()).isEqualTo("ENROLLMENT_NOT_FOUND");
    }

    @Test
    void studentListCanBeFilteredByStatus() {
        UUID me = UUID.randomUUID();
        Enrollment active = enrollment(me, UUID.randomUUID());
        Enrollment cancelled = enrollment(me, UUID.randomUUID());
        cancelled.cancel(me, NOW);
        when(enrollments.findByStudentIdOrderByEnrolledAtDesc(me)).thenReturn(List.of(active, cancelled));

        assertThat(service.forStudent(me, null)).hasSize(2);
        assertThat(service.forStudent(me, EnrollmentStatus.ACTIVE)).extracting(EnrollmentResponse::id)
                .containsExactly(active.getId());
    }

    @Test
    @SuppressWarnings("unchecked")
    void staffSearch() {
        UUID courseId = UUID.randomUUID();
        PageRequest pageable = PageRequest.of(0, 50);
        when(enrollments.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(enrollment(UUID.randomUUID(), courseId)), pageable, 1));

        assertThat(service.search(courseId, null, EnrollmentStatus.ACTIVE, pageable).totalElements()).isEqualTo(1);
    }

    @Test
    void availabilityComparesCapacityWithActiveEnrollments() {
        UUID courseId = UUID.randomUUID();
        when(courseClient.get(courseId, TOKEN)).thenReturn(new CourseInfo(courseId, "GL-DEVOPS", "DevOps", 3, "ACTIVE"));
        when(enrollments.countByCourseIdAndStatus(courseId, EnrollmentStatus.ACTIVE)).thenReturn(3L);

        AvailabilityResponse availability = service.availability(courseId, TOKEN);

        assertThat(availability.remaining()).isZero();
        assertThat(availability.full()).isTrue();

        // Capacite reduite sous le nombre d'inscrits : jamais de places negatives
        when(courseClient.get(courseId, TOKEN)).thenReturn(new CourseInfo(courseId, "GL-DEVOPS", "DevOps", 2, "ACTIVE"));
        assertThat(service.availability(courseId, TOKEN).remaining()).isZero();
    }
}
