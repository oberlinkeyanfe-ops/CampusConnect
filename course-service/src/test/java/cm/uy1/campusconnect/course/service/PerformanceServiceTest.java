package cm.uy1.campusconnect.course.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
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

import cm.uy1.campusconnect.course.domain.Course;
import cm.uy1.campusconnect.course.domain.Grade;
import cm.uy1.campusconnect.course.domain.RosterEntry;
import cm.uy1.campusconnect.course.exception.ApiException;
import cm.uy1.campusconnect.course.repository.CourseRepository;
import cm.uy1.campusconnect.course.repository.GradeRepository;
import cm.uy1.campusconnect.course.repository.RosterRepository;
import cm.uy1.campusconnect.course.security.CurrentUser;
import cm.uy1.campusconnect.course.web.dto.PerformanceDtos.CoursePerformance;
import cm.uy1.campusconnect.course.web.dto.PerformanceDtos.GradeRequest;
import cm.uy1.campusconnect.course.web.dto.PerformanceDtos.MyGrades;
import cm.uy1.campusconnect.course.web.dto.PerformanceDtos.StudentPerformance;

@ExtendWith(MockitoExtension.class)
class PerformanceServiceTest {

    static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    @Mock
    private CourseService courseService;
    @Mock
    private CourseRepository courses;
    @Mock
    private RosterRepository roster;
    @Mock
    private GradeRepository grades;

    private PerformanceService service;
    private Course course;
    private UUID lecturerId;

    @BeforeEach
    void setUp() {
        service = new PerformanceService(courseService, courses, roster, grades, GradingPolicyTest.POLICY,
                Clock.fixed(NOW, ZoneOffset.UTC));
        lecturerId = UUID.randomUUID();
        course = CourseServiceTest.course("INF4057");
        course.assignLecturer(lecturerId, "Pr. Nkoulou", NOW);
    }

    private CurrentUser lecturer() {
        return new CurrentUser(lecturerId, "LECTURER", "Pr. Nkoulou");
    }

    private static RosterEntry enrolled(Course course, String name) {
        RosterEntry entry = new RosterEntry(course.getId(), UUID.randomUUID());
        entry.enroll(UUID.randomUUID(), "26CC0000" + name.length(), name, NOW);
        return entry;
    }

    private static Grade grade(Course course, RosterEntry entry, String cc, String tp, String exam) {
        Grade grade = new Grade(course.getId(), entry.getStudentId());
        grade.record(new BigDecimal(cc), new BigDecimal(tp), new BigDecimal(exam), null, UUID.randomUUID(), NOW);
        return grade;
    }

    @Test
    void assignedLecturerRecordsGradeOfEnrolledStudent() {
        RosterEntry entry = enrolled(course, "Awa Ngono");
        when(courseService.require(course.getId())).thenReturn(course);
        when(roster.findByCourseIdAndStudentId(course.getId(), entry.getStudentId())).thenReturn(Optional.of(entry));
        when(grades.findByCourseIdAndStudentId(course.getId(), entry.getStudentId())).thenReturn(Optional.empty());

        StudentPerformance result = service.recordGrade(course.getId(), entry.getStudentId(),
                new GradeRequest(new BigDecimal("14"), new BigDecimal("16"), new BigDecimal("12"), " Bon travail "),
                lecturer());

        // 0.3 x 14 + 0.2 x 16 + 0.5 x 12 = 4.2 + 3.2 + 6 = 13.40
        assertThat(result.finalMark()).isEqualByComparingTo("13.40");
        assertThat(result.band()).isEqualTo("C");
        assertThat(result.mention()).isEqualTo("Assez bien");
        assertThat(result.passed()).isTrue();
        assertThat(result.comment()).isEqualTo("Bon travail");
        assertThat(result.recordedAt()).isEqualTo(NOW);
        verify(grades).save(any(Grade.class));
    }

    @Test
    void gradeIsRefusedForStudentNotEnrolled() {
        UUID student = UUID.randomUUID();
        when(courseService.require(course.getId())).thenReturn(course);
        when(roster.findByCourseIdAndStudentId(course.getId(), student)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.recordGrade(course.getId(), student,
                new GradeRequest(BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN, null), lecturer()))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("STUDENT_NOT_ENROLLED");
        verify(grades, never()).save(any());
    }

    @Test
    void gradeIsRefusedForStudentWhoCancelledEnrollment() {
        RosterEntry entry = enrolled(course, "Eric Mvondo");
        entry.cancel(NOW);
        when(courseService.require(course.getId())).thenReturn(course);
        when(roster.findByCourseIdAndStudentId(course.getId(), entry.getStudentId())).thenReturn(Optional.of(entry));

        assertThatThrownBy(() -> service.recordGrade(course.getId(), entry.getStudentId(),
                new GradeRequest(BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN, null), lecturer()))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("STUDENT_NOT_ENROLLED");
    }

    @Test
    void anotherLecturerCannotGradeOrSeeTheCourse() {
        CurrentUser other = new CurrentUser(UUID.randomUUID(), "LECTURER", "Dr. Autre");
        when(courseService.require(course.getId())).thenReturn(course);

        assertThatThrownBy(() -> service.recordGrade(course.getId(), UUID.randomUUID(),
                new GradeRequest(BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN, null), other))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("NOT_COURSE_LECTURER");
        assertThatThrownBy(() -> service.coursePerformance(course.getId(), other))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("NOT_COURSE_LECTURER");
    }

    @Test
    void studentRoleIsNeverAllowedToManageGrades() {
        assertThatThrownBy(() -> PerformanceService.checkCanManage(course, new CurrentUser(lecturerId, "STUDENT", "x")))
                .isInstanceOf(ApiException.class);
        PerformanceService.checkCanManage(course, new CurrentUser(UUID.randomUUID(), "ADMIN", "Scolarite"));
    }

    @Test
    void coursePerformanceRanksStudentsAndComputesIndicators() {
        RosterEntry awa = enrolled(course, "Awa");
        RosterEntry brice = enrolled(course, "Brice");
        RosterEntry carine = enrolled(course, "Carine");
        RosterEntry daniel = enrolled(course, "Daniel");
        Grade gAwa = grade(course, awa, "16", "18", "17");      // 16.90 A
        Grade gBrice = grade(course, brice, "8", "10", "7");    //  7.90 F
        Grade gCarine = grade(course, carine, "12", "12", "11"); // 11.50 D
        Grade ghost = grade(course, enrolled(course, "Parti"), "20", "20", "20"); // plus inscrit : ignore
        when(courseService.require(course.getId())).thenReturn(course);
        when(roster.findByCourseIdAndActiveTrue(course.getId())).thenReturn(List.of(daniel, brice, awa, carine));
        when(grades.findByCourseId(course.getId())).thenReturn(List.of(gAwa, gBrice, gCarine, ghost));

        CoursePerformance report = service.coursePerformance(course.getId(),
                new CurrentUser(UUID.randomUUID(), "ADMIN", "Scolarite"));

        assertThat(report.courseCode()).isEqualTo("INF4057");
        assertThat(report.enrolled()).isEqualTo(4);
        assertThat(report.graded()).isEqualTo(3);
        assertThat(report.average()).isEqualByComparingTo("12.10");
        assertThat(report.median()).isEqualByComparingTo("11.50");
        assertThat(report.min()).isEqualByComparingTo("7.90");
        assertThat(report.max()).isEqualByComparingTo("16.90");
        assertThat(report.passRate()).isEqualByComparingTo("66.7");
        assertThat(report.atRisk()).isEqualTo(1);
        assertThat(report.distribution()).containsEntry("A", 1L).containsEntry("D", 1L).containsEntry("F", 1L);
        assertThat(report.students()).extracting(StudentPerformance::studentName)
                .containsExactly("Awa", "Carine", "Brice", "Daniel");
        assertThat(report.students()).extracting(StudentPerformance::rank).containsExactly(1, 2, 3, null);
        assertThat(report.students().get(3).finalMark()).isNull();
    }

    @Test
    void emptyCourseHasNoIndicators() {
        when(courseService.require(course.getId())).thenReturn(course);
        when(roster.findByCourseIdAndActiveTrue(course.getId())).thenReturn(List.of());
        when(grades.findByCourseId(course.getId())).thenReturn(List.of());

        CoursePerformance report = service.coursePerformance(course.getId(), lecturer());

        assertThat(report.enrolled()).isZero();
        assertThat(report.average()).isNull();
        assertThat(report.passRate()).isNull();
        assertThat(report.students()).isEmpty();
    }

    @Test
    void studentTranscriptWeightsAverageByCredits() {
        Course other = CourseServiceTest.course("GL-REQ"); // 6 credits aussi
        Course pending = CourseServiceTest.course("GL-TEST");
        RosterEntry inInf = enrolled(course, "Awa");
        UUID student = inInf.getStudentId();
        RosterEntry inReq = new RosterEntry(other.getId(), student);
        inReq.enroll(UUID.randomUUID(), "26CC00003", "Awa", NOW);
        RosterEntry inTest = new RosterEntry(pending.getId(), student);
        inTest.enroll(UUID.randomUUID(), "26CC00003", "Awa", NOW);
        RosterEntry orphan = new RosterEntry(UUID.randomUUID(), student); // cours supprime entre-temps
        orphan.enroll(UUID.randomUUID(), "26CC00003", "Awa", NOW);

        when(roster.findByStudentIdAndActiveTrue(student)).thenReturn(List.of(inTest, inReq, orphan, inInf));
        when(courses.findByIdIn(any())).thenReturn(List.of(course, other, pending));
        when(grades.findByStudentId(student)).thenReturn(List.of(
                grade(course, inInf, "16", "18", "17"),   // 16.90, valide
                grade(other, inReq, "8", "10", "7")));    //  7.90, non valide

        MyGrades transcript = service.studentGrades(student);

        assertThat(transcript.creditsAttempted()).isEqualTo(12);
        assertThat(transcript.creditsEarned()).isEqualTo(6);
        assertThat(transcript.weightedAverage()).isEqualByComparingTo("12.40");
        assertThat(transcript.courses()).hasSize(3);
        assertThat(transcript.courses().get(0).courseCode()).isEqualTo("GL-REQ");
        assertThat(transcript.courses().get(1).finalMark()).isNull(); // GL-TEST pas encore note
        assertThat(transcript.courses().get(2).band()).isEqualTo("A");
    }

    @Test
    void transcriptWithoutGradesHasNoAverage() {
        UUID student = UUID.randomUUID();
        when(roster.findByStudentIdAndActiveTrue(student)).thenReturn(List.of());
        when(courses.findByIdIn(any())).thenReturn(List.of());
        when(grades.findByStudentId(student)).thenReturn(List.of());

        MyGrades transcript = service.studentGrades(student);

        assertThat(transcript.weightedAverage()).isNull();
        assertThat(transcript.courses()).isEmpty();
    }
}
