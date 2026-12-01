package cm.uy1.campusconnect.enrollment.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Agregat racine du contexte "Inscriptions". L'etudiant est identifie par l'identifiant de son
 * compte (claim sub du jeton) ; le cours par son identifiant dans le Service Cours. Les noms,
 * matricule et intitule sont une copie prise au moment de l'inscription (pour les notifications).
 */
@Entity
@Table(name = "enrollments")
public class Enrollment {

    @Id
    private UUID id;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "course_id", nullable = false)
    private UUID courseId;

    @Column(name = "course_code", nullable = false, length = 20)
    private String courseCode;

    @Column(name = "course_title", nullable = false, length = 150)
    private String courseTitle;

    @Column(length = 20)
    private String matricule;

    @Column(name = "student_name", length = 150)
    private String studentName;

    @Column(name = "student_email", length = 150)
    private String studentEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EnrollmentStatus status;

    @Column(name = "enrolled_at", nullable = false)
    private Instant enrolledAt;

    @Column(name = "enrolled_by", nullable = false)
    private UUID enrolledBy;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancelled_by")
    private UUID cancelledBy;

    @Version
    private long version;

    protected Enrollment() {
    }

    public Enrollment(UUID studentId, UUID courseId) {
        this.id = UUID.randomUUID();
        this.studentId = studentId;
        this.courseId = courseId;
    }

    /** Inscription (ou reinscription apres annulation). */
    public void activate(String courseCode, String courseTitle, String matricule, String studentName,
                         String studentEmail, UUID by, Instant at) {
        this.courseCode = courseCode;
        this.courseTitle = courseTitle;
        this.matricule = matricule;
        this.studentName = studentName;
        this.studentEmail = studentEmail;
        this.status = EnrollmentStatus.ACTIVE;
        this.enrolledAt = at;
        this.enrolledBy = by;
        this.cancelledAt = null;
        this.cancelledBy = null;
    }

    public void cancel(UUID by, Instant at) {
        this.status = EnrollmentStatus.CANCELLED;
        this.cancelledAt = at;
        this.cancelledBy = by;
    }

    public boolean isActive() {
        return status == EnrollmentStatus.ACTIVE;
    }

    public boolean belongsTo(UUID userId) {
        return studentId.equals(userId);
    }

    public UUID getId() {
        return id;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public String getCourseCode() {
        return courseCode;
    }

    public String getCourseTitle() {
        return courseTitle;
    }

    public String getMatricule() {
        return matricule;
    }

    public String getStudentName() {
        return studentName;
    }

    public String getStudentEmail() {
        return studentEmail;
    }

    public EnrollmentStatus getStatus() {
        return status;
    }

    public Instant getEnrolledAt() {
        return enrolledAt;
    }

    public UUID getEnrolledBy() {
        return enrolledBy;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public UUID getCancelledBy() {
        return cancelledBy;
    }
}
