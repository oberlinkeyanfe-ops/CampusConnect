package cm.uy1.campusconnect.course.service;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cm.uy1.campusconnect.course.domain.Course;
import cm.uy1.campusconnect.course.domain.CourseStatus;
import cm.uy1.campusconnect.course.domain.Level;
import cm.uy1.campusconnect.course.domain.Semester;
import cm.uy1.campusconnect.course.exception.ApiException;
import cm.uy1.campusconnect.course.repository.CourseRepository;
import cm.uy1.campusconnect.course.repository.CourseSpecifications;
import cm.uy1.campusconnect.course.repository.RosterRepository;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.AssignLecturerRequest;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.CourseResponse;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.CreateCourseRequest;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.PageResponse;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.UpdateCourseRequest;

/** Gestion du catalogue et affectation des enseignants. */
@Service
public class CourseService {

    private final CourseRepository courses;
    private final RosterRepository roster;
    private final Clock clock;

    public CourseService(CourseRepository courses, RosterRepository roster, Clock clock) {
        this.courses = courses;
        this.roster = roster;
        this.clock = clock;
    }

    @Transactional
    public CourseResponse create(CreateCourseRequest request) {
        String code = normalizeCode(request.code());
        if (courses.existsByCode(code)) {
            throw ApiException.codeAlreadyUsed(code);
        }
        Course course = new Course(code, request.title().trim(), trimToNull(request.description()), request.credits(),
                request.semester(), request.level(), trimToNull(request.program()), request.capacity(), clock.instant());
        if (request.lecturerId() != null) {
            course.assignLecturer(request.lecturerId(), trimToNull(request.lecturerName()), clock.instant());
        }
        try {
            return CourseResponse.from(courses.saveAndFlush(course));
        } catch (DataIntegrityViolationException e) {
            // Deux creations simultanees avec le meme code : la contrainte d'unicite tranche
            throw ApiException.codeAlreadyUsed(code);
        }
    }

    @Transactional
    public CourseResponse update(UUID id, UpdateCourseRequest request) {
        Course course = require(id);
        course.update(request.title().trim(), trimToNull(request.description()), request.credits(), request.semester(),
                request.level(), trimToNull(request.program()), request.capacity(), request.status(), clock.instant());
        return CourseResponse.from(course);
    }

    @Transactional
    public CourseResponse assignLecturer(UUID id, AssignLecturerRequest request) {
        Course course = require(id);
        course.assignLecturer(request.lecturerId(), request.lecturerName().trim(), clock.instant());
        return CourseResponse.from(course);
    }

    @Transactional
    public CourseResponse unassignLecturer(UUID id) {
        Course course = require(id);
        course.unassignLecturer(clock.instant());
        return CourseResponse.from(course);
    }

    /** Suppression reservee aux cours sans inscrit : sinon on archive pour garder l'historique des notes. */
    @Transactional
    public void delete(UUID id) {
        Course course = require(id);
        if (roster.existsByCourseIdAndActiveTrue(course.getId())) {
            throw ApiException.courseHasEnrollments();
        }
        courses.delete(course);
    }

    @Transactional(readOnly = true)
    public CourseResponse get(UUID id) {
        return CourseResponse.from(require(id));
    }

    @Transactional(readOnly = true)
    public CourseResponse getByCode(String code) {
        return courses.findByCode(normalizeCode(code)).map(CourseResponse::from)
                .orElseThrow(ApiException::courseNotFound);
    }

    @Transactional(readOnly = true)
    public PageResponse<CourseResponse> search(String q, Level level, Semester semester, UUID lecturerId,
                                               CourseStatus status, Pageable pageable) {
        return PageResponse.of(courses.findAll(CourseSpecifications.search(q, level, semester, lecturerId, status), pageable)
                .map(CourseResponse::from));
    }

    @Transactional(readOnly = true)
    public List<CourseResponse> taughtBy(UUID lecturerId) {
        return courses.findByLecturerIdOrderByCodeAsc(lecturerId).stream().map(CourseResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public Course require(UUID id) {
        return courses.findById(id).orElseThrow(ApiException::courseNotFound);
    }

    static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
