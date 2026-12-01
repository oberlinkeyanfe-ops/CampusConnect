package cm.uy1.campusconnect.course.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Notes d'un etudiant dans un cours, sur 20 : controle continu, travaux pratiques, examen. */
@Entity
@Table(name = "grades")
public class Grade {

    @Id
    private UUID id;

    @Column(name = "course_id", nullable = false)
    private UUID courseId;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "continuous_assessment", nullable = false, precision = 4, scale = 2)
    private BigDecimal continuousAssessment;

    @Column(name = "practical_work", nullable = false, precision = 4, scale = 2)
    private BigDecimal practicalWork;

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal exam;

    @Column(length = 500)
    private String comment;

    @Column(name = "recorded_by", nullable = false)
    private UUID recordedBy;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Version
    private long version;

    protected Grade() {
    }

    public Grade(UUID courseId, UUID studentId) {
        this.id = UUID.randomUUID();
        this.courseId = courseId;
        this.studentId = studentId;
    }

    public void record(BigDecimal continuousAssessment, BigDecimal practicalWork, BigDecimal exam, String comment,
                       UUID recordedBy, Instant at) {
        this.continuousAssessment = continuousAssessment;
        this.practicalWork = practicalWork;
        this.exam = exam;
        this.comment = comment;
        this.recordedBy = recordedBy;
        this.recordedAt = at;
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

    public BigDecimal getContinuousAssessment() {
        return continuousAssessment;
    }

    public BigDecimal getPracticalWork() {
        return practicalWork;
    }

    public BigDecimal getExam() {
        return exam;
    }

    public String getComment() {
        return comment;
    }

    public UUID getRecordedBy() {
        return recordedBy;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }
}
