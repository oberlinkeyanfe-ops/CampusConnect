package cm.uy1.campusconnect.student.cmm;

import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cm.uy1.campusconnect.student.cmm.CmmDtos.AssessmentRequest;
import cm.uy1.campusconnect.student.cmm.CmmDtos.CmmProfile;
import cm.uy1.campusconnect.student.cmm.CmmDtos.CourseMaturity;
import cm.uy1.campusconnect.student.cmm.CmmDtos.ModelResponse;
import cm.uy1.campusconnect.student.cmm.CmmDtos.QrPayload;
import cm.uy1.campusconnect.student.domain.Student;
import cm.uy1.campusconnect.student.qrcode.QrCodeService;
import cm.uy1.campusconnect.student.service.StudentService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/students")
public class CmmController {

    private final CmmService cmmService;
    private final StudentService studentService;
    private final QrCodeService qrCodeService;

    public CmmController(CmmService cmmService, StudentService studentService, QrCodeService qrCodeService) {
        this.cmmService = cmmService;
        this.studentService = studentService;
        this.qrCodeService = qrCodeService;
    }

    @GetMapping("/cmm/model")
    public ModelResponse model() {
        return cmmService.model();
    }

    @GetMapping("/me/cmm")
    @PreAuthorize("hasRole('STUDENT')")
    public CmmProfile myProfile(@AuthenticationPrincipal Jwt jwt) {
        return cmmService.profile(studentService.requireByUserId(UUID.fromString(jwt.getSubject())).getId());
    }

    @GetMapping("/{id}/cmm")
    public CmmProfile profile(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        Student student = studentService.requireAccess(id, UUID.fromString(jwt.getSubject()), isStaff(jwt));
        return cmmService.profile(student.getId());
    }

    @PutMapping("/{id}/cmm/{courseCode}")
    @PreAuthorize("hasAnyRole('ADMIN','LECTURER')")
    public CourseMaturity assess(@PathVariable UUID id, @PathVariable String courseCode,
                                 @Valid @RequestBody AssessmentRequest request, @AuthenticationPrincipal Jwt jwt) {
        return cmmService.assess(id, courseCode, request, UUID.fromString(jwt.getSubject()));
    }

    @GetMapping("/public/cmm/{token}")
    public CmmProfile publicProfile(@PathVariable UUID token) {
        return cmmService.publicProfile(token);
    }

    @GetMapping(value = "/me/qrcode", produces = MediaType.IMAGE_PNG_VALUE)
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<byte[]> myQrCode(@AuthenticationPrincipal Jwt jwt,
                                           @RequestParam(defaultValue = "300") int size) {
        return png(studentService.requireByUserId(UUID.fromString(jwt.getSubject())), size);
    }

    @GetMapping(value = "/{id}/qrcode", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qrCode(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                         @RequestParam(defaultValue = "300") int size) {
        return png(studentService.requireAccess(id, UUID.fromString(jwt.getSubject()), isStaff(jwt)), size);
    }

    @GetMapping("/{id}/qrcode/payload")
    public QrPayload qrPayload(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return qrCodeService.payload(studentService.requireAccess(id, UUID.fromString(jwt.getSubject()), isStaff(jwt)));
    }

    private ResponseEntity<byte[]> png(Student student, int size) {
        int bounded = Math.max(120, Math.min(size, 1000));
        byte[] image = qrCodeService.png(qrCodeService.payload(student).url(), bounded);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noCache())
                .body(image);
    }

    private static boolean isStaff(Jwt jwt) {
        String role = jwt.getClaimAsString("role");
        return "ADMIN".equals(role) || "LECTURER".equals(role);
    }
}
