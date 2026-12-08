package cm.uy1.campusconnect.student.admission;

import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import cm.uy1.campusconnect.student.admission.AdmissionDtos.AdmissionResponse;
import cm.uy1.campusconnect.student.admission.AdmissionDtos.ApplyRequest;
import cm.uy1.campusconnect.student.admission.AdmissionDtos.PendingCount;
import cm.uy1.campusconnect.student.admission.AdmissionDtos.Receipt;
import cm.uy1.campusconnect.student.admission.AdmissionDtos.RejectRequest;
import cm.uy1.campusconnect.student.admission.AdmissionDtos.TrackRequest;
import cm.uy1.campusconnect.student.admission.AdmissionDtos.Tracking;
import cm.uy1.campusconnect.student.web.dto.PageResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/students/admissions")
public class AdmissionController {

    private final AdmissionService service;

    public AdmissionController(AdmissionService service) {
        this.service = service;
    }

    /** Dépôt d'une demande, sans compte. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Receipt apply(@Valid @RequestBody ApplyRequest request) {
        return service.apply(request);
    }

    /** Suivi par le candidat. En POST pour que le numéro de dossier n'apparaisse dans aucune URL. */
    @PostMapping("/track")
    public Tracking track(@Valid @RequestBody TrackRequest request) {
        return service.track(request.code(), request.email());
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<AdmissionResponse> list(@RequestParam(required = false) AdmissionStatus status,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.of(service.list(status, pageable));
    }

    @GetMapping("/pending-count")
    @PreAuthorize("hasRole('ADMIN')")
    public PendingCount pendingCount() {
        return new PendingCount(service.pendingCount());
    }

    @PostMapping("/{id}/accept")
    @PreAuthorize("hasRole('ADMIN')")
    public AdmissionResponse accept(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.accept(id, UUID.fromString(jwt.getSubject()));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public AdmissionResponse reject(@PathVariable UUID id, @Valid @RequestBody RejectRequest request,
                                    @AuthenticationPrincipal Jwt jwt) {
        return service.reject(id, request.reason(), UUID.fromString(jwt.getSubject()));
    }
}
