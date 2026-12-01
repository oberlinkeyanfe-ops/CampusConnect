package cm.uy1.campusconnect.course.web;

import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cm.uy1.campusconnect.course.security.CurrentUser;
import cm.uy1.campusconnect.course.service.PerformanceService;
import cm.uy1.campusconnect.course.web.dto.PerformanceDtos.CoursePerformance;
import cm.uy1.campusconnect.course.web.dto.PerformanceDtos.GradeRequest;
import cm.uy1.campusconnect.course.web.dto.PerformanceDtos.MyGrades;
import cm.uy1.campusconnect.course.web.dto.PerformanceDtos.StudentPerformance;
import jakarta.validation.Valid;

/** Notes et performance des etudiants par cours. */
@RestController
@RequestMapping("/api/courses")
public class PerformanceController {

    private final PerformanceService performanceService;

    public PerformanceController(PerformanceService performanceService) {
        this.performanceService = performanceService;
    }

    @PutMapping("/{courseId}/grades/{studentId}")
    @PreAuthorize("hasAnyRole('ADMIN','LECTURER')")
    public StudentPerformance recordGrade(@PathVariable UUID courseId, @PathVariable UUID studentId,
                                          @Valid @RequestBody GradeRequest request, @AuthenticationPrincipal Jwt jwt) {
        return performanceService.recordGrade(courseId, studentId, request, CurrentUser.from(jwt));
    }

    @GetMapping("/{courseId}/performance")
    @PreAuthorize("hasAnyRole('ADMIN','LECTURER')")
    public CoursePerformance coursePerformance(@PathVariable UUID courseId, @AuthenticationPrincipal Jwt jwt) {
        return performanceService.coursePerformance(courseId, CurrentUser.from(jwt));
    }

    @GetMapping("/me/grades")
    @PreAuthorize("hasRole('STUDENT')")
    public MyGrades myGrades(@AuthenticationPrincipal Jwt jwt) {
        return performanceService.studentGrades(UUID.fromString(jwt.getSubject()));
    }

    @GetMapping("/students/{studentId}/grades")
    @PreAuthorize("hasAnyRole('ADMIN','LECTURER')")
    public MyGrades studentGrades(@PathVariable UUID studentId) {
        return performanceService.studentGrades(studentId);
    }
}
