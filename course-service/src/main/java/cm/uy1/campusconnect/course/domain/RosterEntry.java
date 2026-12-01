package cm.uy1.campusconnect.course.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Etudiant inscrit a un cours, connu par les evenements de l'Enrollment Service
 * (copie locale en lecture : le Service Cours ne decide pas des inscriptions).
 */
@Entity
@Table(name = "course_roster")
public class RosterEntry {

    @Id
    private UUID id;

    @Column(name = "course_id", nullable = false)
    private UUID courseId;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "enrollment_id", nullable = false)
    private UUID enrollmentId;

    @Column(length = 20)
    private String matricule;

    @Column(name = "student_name", length = 150)
    private String studentName;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "enrolled_at", nullable = false)
    private Instant enrolledAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected RosterEntry() {
    }

    public RosterEntry(UUID courseId, UUID studentId) {
        this.id = UUID.randomUUID();
        this.courseId = courseId;
        this.studentId = studentId;
    }

    public void enroll(UUID enrollmentId, String matricule, String studentName, Instant enrolledAt) {
        this.enrollmentId = enrollmentId;
        this.matricule = matricule;
        this.studentName = studentName;
        this.enrolledAt = enrolledAt;
        this.updatedAt = enrolledAt;
        this.active = true;
    }

    public void cancel(Instant at) {
        this.active = false;
        this.updatedAt = at;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public UUID getEnrollmentId() {
        return enrollmentId;
    }

    public String getMatricule() {
        return matricule;
    }

    public String getStudentName() {
        return studentName;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getEnrolledAt() {
        return enrolledAt;
    }
}
