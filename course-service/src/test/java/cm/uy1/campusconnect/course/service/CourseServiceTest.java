package cm.uy1.campusconnect.course.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;

import cm.uy1.campusconnect.course.domain.Course;
import cm.uy1.campusconnect.course.domain.CourseStatus;
import cm.uy1.campusconnect.course.domain.Level;
import cm.uy1.campusconnect.course.domain.Semester;
import cm.uy1.campusconnect.course.exception.ApiException;
import cm.uy1.campusconnect.course.repository.CourseRepository;
import cm.uy1.campusconnect.course.repository.RosterRepository;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.AssignLecturerRequest;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.CourseResponse;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.CreateCourseRequest;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.UpdateCourseRequest;

@ExtendWith(MockitoExtension.class)
class CourseServiceTest {

    static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    @Mock
    private CourseRepository courses;
    @Mock
    private RosterRepository roster;

    private CourseService service;

    @BeforeEach
    void setUp() {
        service = new CourseService(courses, roster, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    static Course course(String code) {
        return new Course(code, "Architecture logicielle", null, 6, Semester.S1, Level.M1, "Informatique", 2, NOW);
    }

    @Test
    void createNormalizesCodeAndAssignsLecturer() {
        UUID lecturer = UUID.randomUUID();
        when(courses.existsByCode("INF4057")).thenReturn(false);
        when(courses.saveAndFlush(any(Course.class))).thenAnswer(i -> i.getArgument(0));

        CourseResponse created = service.create(new CreateCourseRequest(" inf4057 ", " Architecture ", "  ", 6,
                Semester.S1, Level.M1, " Informatique ", 120, lecturer, " Pr. Nkoulou "));

        assertThat(created.code()).isEqualTo("INF4057");
        assertThat(created.title()).isEqualTo("Architecture");
        assertThat(created.description()).isNull();
        assertThat(created.program()).isEqualTo("Informatique");
        assertThat(created.status()).isEqualTo(CourseStatus.ACTIVE);
        assertThat(created.lecturerId()).isEqualTo(lecturer);
        assertThat(created.lecturerName()).isEqualTo("Pr. Nkoulou");
        assertThat(created.createdAt()).isEqualTo(NOW);
    }

    @Test
    void createWithoutLecturerLeavesCourseUnassigned() {
        when(courses.existsByCode("GL-MOD")).thenReturn(false);
        when(courses.saveAndFlush(any(Course.class))).thenAnswer(i -> i.getArgument(0));

        CourseResponse created = service.create(new CreateCourseRequest("GL-MOD", "Modelisation", null, 5,
                Semester.S1, Level.L3, null, 80, null, null));

        assertThat(created.lecturerId()).isNull();
        assertThat(created.program()).isNull();
    }

    @Test
    void createRejectsDuplicateCode() {
        when(courses.existsByCode("INF4057")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateCourseRequest("INF4057", "Architecture", null, 6,
                Semester.S1, Level.M1, null, 120, null, null)))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("COURSE_CODE_ALREADY_USED");
        verify(courses, never()).saveAndFlush(any());
    }

    @Test
    void concurrentCreationWithSameCodeIsReportedAsConflict() {
        when(courses.existsByCode("INF4057")).thenReturn(false);
        when(courses.saveAndFlush(any(Course.class))).thenThrow(new DataIntegrityViolationException("uk"));

        assertThatThrownBy(() -> service.create(new CreateCourseRequest("INF4057", "Architecture", null, 6,
                Semester.S1, Level.M1, null, 120, null, null)))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void updateChangesCatalogueDataButNotCode() {
        Course course = course("INF4057");
        when(courses.findById(course.getId())).thenReturn(Optional.of(course));

        CourseResponse updated = service.update(course.getId(), new UpdateCourseRequest("Microservices", "Docker, K8s",
                5, Semester.S2, Level.M2, "Genie logiciel", 150, CourseStatus.ARCHIVED));

        assertThat(updated.code()).isEqualTo("INF4057");
        assertThat(updated.title()).isEqualTo("Microservices");
        assertThat(updated.capacity()).isEqualTo(150);
        assertThat(updated.status()).isEqualTo(CourseStatus.ARCHIVED);
        assertThat(updated.semester()).isEqualTo(Semester.S2);
    }

    @Test
    void lecturerCanBeAssignedThenRemoved() {
        Course course = course("INF4057");
        UUID lecturer = UUID.randomUUID();
        when(courses.findById(course.getId())).thenReturn(Optional.of(course));

        assertThat(service.assignLecturer(course.getId(), new AssignLecturerRequest(lecturer, " Dr. Abena ")).lecturerName())
                .isEqualTo("Dr. Abena");
        assertThat(course.isTaughtBy(lecturer)).isTrue();

        CourseResponse unassigned = service.unassignLecturer(course.getId());
        assertThat(unassigned.lecturerId()).isNull();
        assertThat(course.isTaughtBy(lecturer)).isFalse();
    }

    @Test
    void deleteIsRefusedWhileStudentsAreEnrolled() {
        Course course = course("INF4057");
        when(courses.findById(course.getId())).thenReturn(Optional.of(course));
        when(roster.existsByCourseIdAndActiveTrue(course.getId())).thenReturn(true);

        assertThatThrownBy(() -> service.delete(course.getId()))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("COURSE_HAS_ENROLLMENTS");
        verify(courses, never()).delete(any(Course.class));
    }

    @Test
    void deleteRemovesCourseWithoutEnrollments() {
        Course course = course("INF4057");
        when(courses.findById(course.getId())).thenReturn(Optional.of(course));
        when(roster.existsByCourseIdAndActiveTrue(course.getId())).thenReturn(false);

        service.delete(course.getId());

        verify(courses).delete(course);
    }

    @Test
    void lookupsByIdAndCode() {
        Course course = course("GL-TEST");
        when(courses.findById(course.getId())).thenReturn(Optional.of(course));
        when(courses.findByCode("GL-TEST")).thenReturn(Optional.of(course));
        UUID unknown = UUID.randomUUID();
        when(courses.findById(unknown)).thenReturn(Optional.empty());
        when(courses.findByCode("NOPE")).thenReturn(Optional.empty());

        assertThat(service.get(course.getId()).code()).isEqualTo("GL-TEST");
        assertThat(service.getByCode(" gl-test ").id()).isEqualTo(course.getId());
        assertThatThrownBy(() -> service.get(unknown))
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThatThrownBy(() -> service.getByCode("nope"))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("COURSE_NOT_FOUND");
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchAndLecturerCourses() {
        Course course = course("INF4057");
        UUID lecturer = UUID.randomUUID();
        PageRequest pageable = PageRequest.of(0, 20);
        when(courses.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(course), pageable, 1));
        when(courses.findByLecturerIdOrderByCodeAsc(lecturer)).thenReturn(List.of(course));

        assertThat(service.search("archi", Level.M1, Semester.S1, null, CourseStatus.ACTIVE, pageable).totalElements())
                .isEqualTo(1);
        assertThat(service.taughtBy(lecturer)).extracting(CourseResponse::code).containsExactly("INF4057");
    }
}
