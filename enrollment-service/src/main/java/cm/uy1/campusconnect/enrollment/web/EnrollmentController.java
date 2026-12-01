package cm.uy1.campusconnect.enrollment.web;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import cm.uy1.campusconnect.enrollment.domain.EnrollmentStatus;
import cm.uy1.campusconnect.enrollment.security.CurrentUser;
import cm.uy1.campusconnect.enrollment.service.EnrollmentService;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.AvailabilityResponse;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.CreateEnrollmentRequest;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.EnrollmentResponse;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.PageResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/enrollments")
public class EnrollmentController {

    private final EnrollmentService enrollmentService;

    public EnrollmentController(EnrollmentService enrollmentService) {
        this.enrollmentService = enrollmentService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('STUDENT','ADMIN')")
    public ResponseEntity<EnrollmentResponse> enroll(@Valid @RequestBody CreateEnrollmentRequest request,
                                                     @AuthenticationPrincipal Jwt jwt) {
        EnrollmentResponse created = enrollmentService.enroll(request, CurrentUser.from(jwt), jwt.getTokenValue());
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri())
                .body(created);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('STUDENT')")
    public List<EnrollmentResponse> mine(@RequestParam(required = false) EnrollmentStatus status,
                                         @AuthenticationPrincipal Jwt jwt) {
        return enrollmentService.forStudent(UUID.fromString(jwt.getSubject()), status);
    }

    /** Liste des inscriptions (par cours pour un enseignant, ou par etudiant pour la scolarite). */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','LECTURER')")
    public PageResponse<EnrollmentResponse> search(@RequestParam(required = false) UUID courseId,
                                                   @RequestParam(required = false) UUID studentId,
                                                   @RequestParam(required = false) EnrollmentStatus status,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "50") int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.max(1, Math.min(size, 200)),
                Sort.by(Sort.Direction.DESC, "enrolledAt"));
        return enrollmentService.search(courseId, studentId, status, pageable);
    }

    @GetMapping("/{id}")
    public EnrollmentResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return enrollmentService.get(id, CurrentUser.from(jwt));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('STUDENT','ADMIN')")
    public EnrollmentResponse cancel(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return enrollmentService.cancel(id, CurrentUser.from(jwt));
    }

    @GetMapping("/courses/{courseId}/availability")
    public AvailabilityResponse availability(@PathVariable UUID courseId, @AuthenticationPrincipal Jwt jwt) {
        return enrollmentService.availability(courseId, jwt.getTokenValue());
    }
}
