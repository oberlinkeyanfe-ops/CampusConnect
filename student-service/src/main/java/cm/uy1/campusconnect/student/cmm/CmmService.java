package cm.uy1.campusconnect.student.cmm;

import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cm.uy1.campusconnect.student.cmm.CmmDtos.AssessmentRequest;
import cm.uy1.campusconnect.student.cmm.CmmDtos.CmmProfile;
import cm.uy1.campusconnect.student.cmm.CmmDtos.CourseMaturity;
import cm.uy1.campusconnect.student.cmm.CmmDtos.CourseView;
import cm.uy1.campusconnect.student.cmm.CmmDtos.KpaScore;
import cm.uy1.campusconnect.student.cmm.CmmDtos.KpaView;
import cm.uy1.campusconnect.student.cmm.CmmDtos.LevelView;
import cm.uy1.campusconnect.student.cmm.CmmDtos.ModelResponse;
import cm.uy1.campusconnect.student.cmm.CmmDtos.StudentSummary;
import cm.uy1.campusconnect.student.config.StudentProperties;
import cm.uy1.campusconnect.student.domain.Student;
import cm.uy1.campusconnect.student.exception.ApiException;
import cm.uy1.campusconnect.student.repository.StudentRepository;

@Service
public class CmmService {

    private final CmmCourseRepository courseRepository;
    private final CmmAssessmentRepository assessmentRepository;
    private final StudentRepository studentRepository;
    private final int threshold;

    public CmmService(CmmCourseRepository courseRepository,
                      CmmAssessmentRepository assessmentRepository,
                      StudentRepository studentRepository,
                      StudentProperties properties) {
        this.courseRepository = courseRepository;
        this.assessmentRepository = assessmentRepository;
        this.studentRepository = studentRepository;
        this.threshold = properties.cmm().satisfactionThreshold();
    }

    @Transactional(readOnly = true)
    public ModelResponse model() {
        List<LevelView> levels = Arrays.stream(MaturityLevel.values())
                .map(l -> new LevelView(l.rank(), l.name(), l.label(), l.description(),
                        KeyProcessArea.forLevel(l).stream().map(CmmService::toView).toList()))
                .toList();
        List<CourseView> courses = courseRepository.findAllByOrderByCodeAsc().stream()
                .map(c -> new CourseView(c.getCode(), c.getTitle(), c.getDescription()))
                .toList();
        return new ModelResponse(threshold, levels, courses);
    }

    @Transactional
    public CourseMaturity assess(UUID studentId, String courseCode, AssessmentRequest request, UUID assessorId) {
        Student student = studentRepository.findById(studentId).orElseThrow(ApiException::notFound);
        CmmCourse course = findCourse(courseCode);
        Map<KeyProcessArea, CmmAssessment> existing = assessmentRepository
                .findByStudentIdAndCourseCode(student.getId(), course.getCode()).stream()
                .collect(Collectors.toMap(CmmAssessment::getKpa, Function.identity()));

        request.scores().forEach((kpa, score) -> {
            CmmAssessment assessment = existing.computeIfAbsent(kpa,
                    k -> new CmmAssessment(student.getId(), course.getCode(), k));
            assessment.record(score, request.comment(), assessorId);
            assessmentRepository.save(assessment);
        });
        return toCourseMaturity(course, List.copyOf(existing.values()));
    }

    @Transactional(readOnly = true)
    public CmmProfile profile(UUID studentId) {
        Student student = studentRepository.findById(studentId).orElseThrow(ApiException::notFound);
        return buildProfile(student);
    }

    /** Vue publique obtenue en scannant le QR code de la carte etudiant. */
    @Transactional(readOnly = true)
    public CmmProfile publicProfile(UUID publicToken) {
        Student student = studentRepository.findByPublicToken(publicToken).orElseThrow(ApiException::notFound);
        return buildProfile(student);
    }

    private CmmProfile buildProfile(Student student) {
        Map<String, CmmCourse> courses = courseRepository.findAllByOrderByCodeAsc().stream()
                .collect(Collectors.toMap(CmmCourse::getCode, Function.identity()));
        Map<String, List<CmmAssessment>> byCourse = assessmentRepository.findByStudentId(student.getId()).stream()
                .collect(Collectors.groupingBy(CmmAssessment::getCourseCode));

        List<CourseMaturity> perCourse = byCourse.entrySet().stream()
                .filter(e -> courses.containsKey(e.getKey()))
                .map(e -> toCourseMaturity(courses.get(e.getKey()), e.getValue()))
                .sorted(Comparator.comparing(CourseMaturity::courseCode))
                .toList();
        List<MaturityLevel> levels = perCourse.stream().map(c -> MaturityLevel.ofRank(c.level())).toList();
        MaturityLevel overall = MaturityCalculator.overall(levels);

        StudentSummary summary = new StudentSummary(student.getId(), student.getMatricule(), student.getFirstName(),
                student.getLastName(), student.getProgram(), student.getLevel().name());
        double average = Math.round(MaturityCalculator.average(levels) * 10.0) / 10.0;
        return new CmmProfile(summary, overall.rank(), overall.label(), average, perCourse);
    }

    private CourseMaturity toCourseMaturity(CmmCourse course, List<CmmAssessment> assessments) {
        Map<KeyProcessArea, CmmAssessment> byKpa = new EnumMap<>(KeyProcessArea.class);
        assessments.forEach(a -> byKpa.put(a.getKpa(), a));
        Map<KeyProcessArea, Integer> scores = new EnumMap<>(KeyProcessArea.class);
        byKpa.forEach((k, a) -> scores.put(k, a.getScore()));

        MaturityLevel level = MaturityCalculator.levelOf(scores, threshold);
        List<KpaScore> kpas = Arrays.stream(KeyProcessArea.values())
                .map(k -> {
                    CmmAssessment a = byKpa.get(k);
                    Integer score = a == null ? null : a.getScore();
                    return new KpaScore(k.name(), k.title(), k.level().rank(), score,
                            MaturityCalculator.isSatisfied(score, threshold), a == null ? null : a.getComment());
                })
                .toList();
        Instant last = assessments.stream().map(CmmAssessment::getAssessedAt).filter(Objects::nonNull)
                .max(Comparator.naturalOrder()).orElse(null);
        return new CourseMaturity(course.getCode(), course.getTitle(), level.rank(), level.label(),
                MaturityCalculator.progressToNextLevel(scores, level, threshold), kpas, last);
    }

    private CmmCourse findCourse(String code) {
        return courseRepository.findById(code.trim().toUpperCase())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COURSE_NOT_FOUND",
                        "Cours inconnu dans le referentiel CMM : " + code));
    }

    private static KpaView toView(KeyProcessArea k) {
        return new KpaView(k.name(), k.title(), k.description(), k.level().rank());
    }
}
