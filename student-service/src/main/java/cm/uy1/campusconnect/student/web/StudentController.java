package cm.uy1.campusconnect.student.web;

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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import cm.uy1.campusconnect.student.domain.Level;
import cm.uy1.campusconnect.student.domain.StudentStatus;
import cm.uy1.campusconnect.student.service.StudentService;
import cm.uy1.campusconnect.student.web.dto.CreateStudentRequest;
import cm.uy1.campusconnect.student.web.dto.PageResponse;
import cm.uy1.campusconnect.student.web.dto.StudentResponse;
import cm.uy1.campusconnect.student.web.dto.StudentStatsResponse;
import cm.uy1.campusconnect.student.web.dto.UpdateMyProfileRequest;
import cm.uy1.campusconnect.student.web.dto.UpdateStudentRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/students")
public class StudentController {

    private static final String STAFF = "hasAnyRole('ADMIN','LECTURER')";

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StudentResponse> create(@Valid @RequestBody CreateStudentRequest request) {
        StudentResponse created = studentService.create(request);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri())
                .body(created);
    }

    @GetMapping
    @PreAuthorize(STAFF)
    public PageResponse<StudentResponse> list(@RequestParam(required = false) String q,
                                              @RequestParam(required = false) Level level,
                                              @RequestParam(required = false) String program,
                                              @RequestParam(required = false) StudentStatus status,
                                              @RequestParam(defaultValue = "0") @Min(0) int page,
                                              @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        PageRequest pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("lastName", "firstName"));
        return PageResponse.of(studentService.search(q, level, program, status, pageable));
    }

    @GetMapping("/stats")
    @PreAuthorize(STAFF)
    public StudentStatsResponse stats() {
        return studentService.stats();
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('STUDENT')")
    public StudentResponse me(@AuthenticationPrincipal Jwt jwt) {
        return studentService.getByUserId(UUID.fromString(jwt.getSubject()));
    }

    @PatchMapping("/me")
    @PreAuthorize("hasRole('STUDENT')")
    public StudentResponse updateMe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateMyProfileRequest request) {
        return studentService.updateOwnProfile(UUID.fromString(jwt.getSubject()), request);
    }

    @GetMapping("/{id}")
    public StudentResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        String role = jwt.getClaimAsString("role");
        if ("ADMIN".equals(role) || "LECTURER".equals(role)) {
            return studentService.get(id);
        }
        return studentService.getForAccount(id, UUID.fromString(jwt.getSubject()));
    }

    @GetMapping("/matricule/{matricule}")
    @PreAuthorize(STAFF)
    public StudentResponse byMatricule(@PathVariable String matricule) {
        return studentService.getByMatricule(matricule);
    }

    @GetMapping("/by-user/{userId}")
    @PreAuthorize(STAFF)
    public StudentResponse byUser(@PathVariable UUID userId) {
        return studentService.getByUserId(userId);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public StudentResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateStudentRequest request) {
        return studentService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        studentService.delete(id);
    }
}
