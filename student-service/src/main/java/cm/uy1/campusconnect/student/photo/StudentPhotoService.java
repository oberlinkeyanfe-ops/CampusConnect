package cm.uy1.campusconnect.student.photo;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cm.uy1.campusconnect.student.domain.Student;
import cm.uy1.campusconnect.student.exception.ApiException;
import cm.uy1.campusconnect.student.repository.StudentRepository;
import cm.uy1.campusconnect.student.service.StudentService;

/** Dépôt, lecture et retrait de la photo d'identité. */
@Service
public class StudentPhotoService {

    private final StudentPhotoRepository photos;
    private final StudentRepository students;
    private final StudentService studentService;
    private final PhotoPolicy policy;
    private final Clock clock;

    public StudentPhotoService(StudentPhotoRepository photos, StudentRepository students,
                               StudentService studentService, PhotoPolicy policy, Clock clock) {
        this.photos = photos;
        this.students = students;
        this.studentService = studentService;
        this.policy = policy;
        this.clock = clock;
    }

    /** Photo du dossier rattaché au compte connecté. */
    @Transactional
    public Instant storeForAccount(UUID accountId, byte[] upload) {
        return store(studentService.requireByUserId(accountId), upload);
    }

    /** Dépôt par la scolarité, pour n'importe quel dossier. */
    @Transactional
    public Instant storeForStudent(UUID studentId, byte[] upload) {
        return store(studentService.requireAccess(studentId, null, true), upload);
    }

    private Instant store(Student student, byte[] upload) {
        // La validation précède toute écriture : un fichier refusé ne laisse aucune trace.
        PhotoPolicy.NormalizedPhoto normalized = policy.normalize(upload);
        Instant now = clock.instant();
        photos.findById(student.getId())
                .ifPresentOrElse(
                        existing -> existing.replace(normalized, now),
                        () -> photos.save(new StudentPhoto(student.getId(), normalized, now)));
        student.markPhoto(now);
        return now;
    }

    @Transactional(readOnly = true)
    public StudentPhoto ownPhoto(UUID accountId) {
        return require(studentService.requireByUserId(accountId).getId());
    }

    /** L'étudiant ne voit que sa photo ; le personnel voit celles de tous les dossiers. */
    @Transactional(readOnly = true)
    public StudentPhoto photoFor(UUID studentId, UUID accountId, boolean staff) {
        return require(studentService.requireAccess(studentId, accountId, staff).getId());
    }

    /** Photo du profil public, retrouvée par le jeton du QR code. */
    @Transactional(readOnly = true)
    public StudentPhoto publicPhoto(UUID publicToken) {
        Student student = students.findByPublicToken(publicToken).orElseThrow(ApiException::notFound);
        return require(student.getId());
    }

    @Transactional
    public void removeForAccount(UUID accountId) {
        remove(studentService.requireByUserId(accountId));
    }

    @Transactional
    public void removeForStudent(UUID studentId) {
        remove(studentService.requireAccess(studentId, null, true));
    }

    private void remove(Student student) {
        photos.findById(student.getId()).ifPresent(photos::delete);
        student.markPhoto(null);
    }

    private StudentPhoto require(UUID studentId) {
        return photos.findById(studentId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "PHOTO_NOT_FOUND", "Aucune photo pour ce dossier"));
    }
}
