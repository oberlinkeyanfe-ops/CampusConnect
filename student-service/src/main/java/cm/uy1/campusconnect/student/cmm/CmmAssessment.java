package cm.uy1.campusconnect.student.cmm;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cmm_assessments")
public class CmmAssessment {

    @Id
    private UUID id;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "course_code", nullable = false, length = 20)
    private String courseCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private KeyProcessArea kpa;

    @Column(nullable = false)
    private int score;

    @Column(length = 500)
    private String comment;

    @Column(name = "assessed_by")
    private UUID assessedBy;

    @Column(name = "assessed_at", nullable = false)
    private Instant assessedAt;

    protected CmmAssessment() {
    }

    public CmmAssessment(UUID studentId, String courseCode, KeyProcessArea kpa) {
        this.id = UUID.randomUUID();
        this.studentId = studentId;
        this.courseCode = courseCode;
        this.kpa = kpa;
    }

    public void record(int newScore, String newComment, UUID assessor) {
        this.score = newScore;
        this.comment = newComment;
        this.assessedBy = assessor;
        this.assessedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public String getCourseCode() {
        return courseCode;
    }

    public KeyProcessArea getKpa() {
        return kpa;
    }

    public int getScore() {
        return score;
    }

    public String getComment() {
        return comment;
    }

    public UUID getAssessedBy() {
        return assessedBy;
    }

    public Instant getAssessedAt() {
        return assessedAt;
    }
}
