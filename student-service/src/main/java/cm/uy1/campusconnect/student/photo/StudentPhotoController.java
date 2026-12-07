package cm.uy1.campusconnect.student.photo;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import cm.uy1.campusconnect.student.exception.ApiException;

/**
 * Photo d'identité des étudiants.
 *
 * <p>L'étudiant dépose et retire la sienne ; la scolarité peut le faire pour tout dossier ;
 * les enseignants la consultent. Le profil public l'expose par le jeton du QR code.
 */
@RestController
@RequestMapping("/api/students")
public class StudentPhotoController {

    private final StudentPhotoService service;

    public StudentPhotoController(StudentPhotoService service) {
        this.service = service;
    }

    @PutMapping(path = "/me/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('STUDENT')")
    public Map<String, Instant> uploadOwn(@AuthenticationPrincipal Jwt jwt, @RequestPart("file") MultipartFile file) {
        return uploaded(service.storeForAccount(account(jwt), bytes(file)));
    }

    @GetMapping("/me/photo")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<byte[]> own(@AuthenticationPrincipal Jwt jwt) {
        return image(service.ownPhoto(account(jwt)), false);
    }

    @DeleteMapping("/me/photo")
    @PreAuthorize("hasRole('STUDENT')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeOwn(@AuthenticationPrincipal Jwt jwt) {
        service.removeForAccount(account(jwt));
    }

    @PutMapping(path = "/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Instant> upload(@PathVariable UUID id, @RequestPart("file") MultipartFile file) {
        return uploaded(service.storeForStudent(id, bytes(file)));
    }

    @GetMapping("/{id}/photo")
    public ResponseEntity<byte[]> get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        String role = jwt.getClaimAsString("role");
        boolean staff = "ADMIN".equals(role) || "LECTURER".equals(role);
        return image(service.photoFor(id, account(jwt), staff), false);
    }

    @DeleteMapping("/{id}/photo")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable UUID id) {
        service.removeForStudent(id);
    }

    @GetMapping("/public/photo/{token}")
    public ResponseEntity<byte[]> publicPhoto(@PathVariable UUID token) {
        return image(service.publicPhoto(token), true);
    }

    private static UUID account(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    private static Map<String, Instant> uploaded(Instant when) {
        return Map.of("photoUpdatedAt", when);
    }

    private static byte[] bytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "PHOTO_UNREADABLE",
                    "Le fichier est illisible ou endommagé");
        }
    }

    /**
     * Les photos privées ne sont jamais mises en cache par un intermédiaire ; la photo publique peut
     * l'être brièvement. L'interface ajoute la date de dépôt à l'URL pour forcer le rafraîchissement.
     */
    private static ResponseEntity<byte[]> image(StudentPhoto photo, boolean publicly) {
        CacheControl cache = publicly
                ? CacheControl.maxAge(Duration.ofMinutes(10)).cachePublic()
                : CacheControl.maxAge(Duration.ofMinutes(10)).cachePrivate();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.getContentType()))
                .cacheControl(cache)
                .lastModified(photo.getUpdatedAt())
                .body(photo.getContent());
    }
}
