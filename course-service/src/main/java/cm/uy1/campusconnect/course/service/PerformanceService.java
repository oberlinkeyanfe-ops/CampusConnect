package cm.uy1.campusconnect.course.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
import cm.uy1.campusconnect.course.web.dto.PerformanceDtos.MyCourseGrade;
import cm.uy1.campusconnect.course.web.dto.PerformanceDtos.MyGrades;
import cm.uy1.campusconnect.course.web.dto.PerformanceDtos.StudentPerformance;

/**
 * Suivi de la performance des etudiants par cours : saisie des notes par l'enseignant du cours,
 * releve et indicateurs du cours (moyenne, mediane, taux de reussite, repartition des mentions,
 * etudiants en difficulte), releve personnel de l'etudiant.
 */
@Service
public class PerformanceService {

    private final CourseService courseService;
    private final CourseRepository courses;
    private final RosterRepository roster;
    private final GradeRepository grades;
    private final GradingPolicy policy;
    private final Clock clock;

    public PerformanceService(CourseService courseService, CourseRepository courses, RosterRepository roster,
                              GradeRepository grades, GradingPolicy policy, Clock clock) {
        this.courseService = courseService;
        this.courses = courses;
        this.roster = roster;
        this.grades = grades;
        this.policy = policy;
        this.clock = clock;
    }

    @Transactional
    public StudentPerformance recordGrade(UUID courseId, UUID studentId, GradeRequest request, CurrentUser user) {
        Course course = courseService.require(courseId);
        checkCanManage(course, user);
        RosterEntry entry = roster.findByCourseIdAndStudentId(courseId, studentId)
                .filter(RosterEntry::isActive)
                .orElseThrow(ApiException::studentNotEnrolled);

        Grade grade = grades.findByCourseIdAndStudentId(courseId, studentId)
                .orElseGet(() -> new Grade(courseId, studentId));
        grade.record(request.continuousAssessment(), request.practicalWork(), request.exam(),
                trimToNull(request.comment()), user.id(), clock.instant());
        grades.save(grade);
        return toPerformance(entry, grade, null);
    }

    @Transactional(readOnly = true)
    public CoursePerformance coursePerformance(UUID courseId, CurrentUser user) {
        Course course = courseService.require(courseId);
        checkCanManage(course, user);

        List<RosterEntry> enrolled = roster.findByCourseIdAndActiveTrue(courseId);
        Map<UUID, Grade> byStudent = grades.findByCourseId(courseId).stream()
                .collect(Collectors.toMap(Grade::getStudentId, Function.identity()));

        // Seuls les etudiants encore inscrits entrent dans les indicateurs
        List<BigDecimal> finals = enrolled.stream()
                .map(e -> byStudent.get(e.getStudentId()))
                .filter(g -> g != null)
                .map(policy::finalMark)
                .toList();
        List<BigDecimal> ranking = finals.stream().sorted(Comparator.reverseOrder()).toList();

        List<StudentPerformance> rows = new ArrayList<>();
        for (RosterEntry entry : enrolled) {
            Grade grade = byStudent.get(entry.getStudentId());
            Integer rank = grade == null ? null : ranking.indexOf(policy.finalMark(grade)) + 1;
            rows.add(toPerformance(entry, grade, rank));
        }
        // Classement : notes decroissantes, puis etudiants non notes par ordre alphabetique
        rows.sort(Comparator.comparing(StudentPerformance::finalMark, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(StudentPerformance::studentName, Comparator.nullsLast(Comparator.naturalOrder())));

        int atRisk = (int) finals.stream().filter(m -> !policy.passed(m)).count();
        return new CoursePerformance(course.getId(), course.getCode(), course.getTitle(), course.getLecturerName(),
                enrolled.size(), finals.size(),
                PerformanceStatistics.average(finals), PerformanceStatistics.median(finals),
                PerformanceStatistics.min(finals), PerformanceStatistics.max(finals),
                PerformanceStatistics.passRate(finals, policy.passMark()), policy.passMark(),
                PerformanceStatistics.distribution(finals), atRisk, rows);
    }

    /** Releve d'un etudiant sur tous les cours ou il est inscrit. */
    @Transactional(readOnly = true)
    public MyGrades studentGrades(UUID studentId) {
        List<RosterEntry> entries = roster.findByStudentIdAndActiveTrue(studentId);
        Map<UUID, Course> byId = courses.findByIdIn(entries.stream().map(RosterEntry::getCourseId).toList()).stream()
                .collect(Collectors.toMap(Course::getId, Function.identity()));
        Map<UUID, Grade> gradeByCourse = grades.findByStudentId(studentId).stream()
                .collect(Collectors.toMap(Grade::getCourseId, Function.identity()));

        List<MyCourseGrade> lines = new ArrayList<>();
        int attempted = 0;
        int earned = 0;
        BigDecimal weightedSum = BigDecimal.ZERO;
        for (RosterEntry entry : entries) {
            Course course = byId.get(entry.getCourseId());
            if (course == null) {
                continue;
            }
            Grade grade = gradeByCourse.get(course.getId());
            if (grade == null) {
                lines.add(new MyCourseGrade(course.getId(), course.getCode(), course.getTitle(), course.getCredits(),
                        course.getSemester(), null, null, null, null, null, null, null));
                continue;
            }
            BigDecimal mark = policy.finalMark(grade);
            GradeBand band = GradeBand.of(mark);
            boolean passed = policy.passed(mark);
            attempted += course.getCredits();
            earned += passed ? course.getCredits() : 0;
            weightedSum = weightedSum.add(mark.multiply(BigDecimal.valueOf(course.getCredits())));
            lines.add(new MyCourseGrade(course.getId(), course.getCode(), course.getTitle(), course.getCredits(),
                    course.getSemester(), grade.getContinuousAssessment(), grade.getPracticalWork(), grade.getExam(),
                    mark, band.name(), band.mention(), passed));
        }
        lines.sort(Comparator.comparing(MyCourseGrade::courseCode));
        BigDecimal average = attempted == 0 ? null
                : weightedSum.divide(BigDecimal.valueOf(attempted), 2, RoundingMode.HALF_UP);
        return new MyGrades(studentId, attempted, earned, average, lines);
    }

    /** La scolarite gere tous les cours ; un enseignant, seulement ceux qui lui sont affectes. */
    static void checkCanManage(Course course, CurrentUser user) {
        if (!user.isAdmin() && !(user.isLecturer() && course.isTaughtBy(user.id()))) {
            throw ApiException.notCourseLecturer();
        }
    }

    private StudentPerformance toPerformance(RosterEntry entry, Grade grade, Integer rank) {
        if (grade == null) {
            return new StudentPerformance(entry.getStudentId(), entry.getMatricule(), entry.getStudentName(),
                    null, null, null, null, null, null, null, null, null, null);
        }
        BigDecimal mark = policy.finalMark(grade);
        GradeBand band = GradeBand.of(mark);
        return new StudentPerformance(entry.getStudentId(), entry.getMatricule(), entry.getStudentName(),
                grade.getContinuousAssessment(), grade.getPracticalWork(), grade.getExam(), mark, band.name(),
                band.mention(), policy.passed(mark), rank, grade.getComment(), grade.getRecordedAt());
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
