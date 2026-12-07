package cm.uy1.campusconnect.course.web;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import cm.uy1.campusconnect.course.domain.CourseStatus;
import cm.uy1.campusconnect.course.domain.Level;
import cm.uy1.campusconnect.course.domain.Semester;
import cm.uy1.campusconnect.course.service.CourseService;
import cm.uy1.campusconnect.course.timetable.TimetableService;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.AssignLecturerRequest;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.CourseResponse;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.CreateCourseRequest;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.PageResponse;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.UpdateCourseRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/courses")
public class CourseController {

    private final CourseService courseService;
    private final TimetableService timetable;

    public CourseController(CourseService courseService, TimetableService timetable) {
        this.courseService = courseService;
        this.timetable = timetable;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CourseResponse> create(@Valid @RequestBody CreateCourseRequest request) {
        CourseResponse created = courseService.create(request);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri())
                .body(created);
    }

    /** Catalogue : consultable par tous les utilisateurs connectes (les etudiants y choisissent leurs cours). */
    @GetMapping
    public PageResponse<CourseResponse> list(@RequestParam(required = false) String q,
                                             @RequestParam(required = false) Level level,
                                             @RequestParam(required = false) Semester semester,
                                             @RequestParam(required = false) UUID lecturerId,
                                             @RequestParam(required = false) CourseStatus status,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.max(1, Math.min(size, 100)), Sort.by("code"));
        return courseService.search(q, level, semester, lecturerId, status, pageable);
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('LECTURER')")
    public List<CourseResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return courseService.taughtBy(UUID.fromString(jwt.getSubject()));
    }

    @GetMapping("/{id}")
    public CourseResponse get(@PathVariable UUID id) {
        return courseService.get(id);
    }

    @GetMapping("/code/{code}")
    public CourseResponse byCode(@PathVariable String code) {
        return courseService.getByCode(code);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public CourseResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateCourseRequest request) {
        return courseService.update(id, request);
    }

    @PutMapping("/{id}/lecturer")
    @PreAuthorize("hasRole('ADMIN')")
    public CourseResponse assignLecturer(@PathVariable UUID id, @Valid @RequestBody AssignLecturerRequest request) {
        // Un enseignant ne peut pas reprendre un cours dont les séances chevauchent les siennes.
        timetable.assertLecturerAvailable(id, request.lecturerId());
        return courseService.assignLecturer(id, request);
    }

    @DeleteMapping("/{id}/lecturer")
    @PreAuthorize("hasRole('ADMIN')")
    public CourseResponse unassignLecturer(@PathVariable UUID id) {
        return courseService.unassignLecturer(id);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        courseService.delete(id);
    }
}
