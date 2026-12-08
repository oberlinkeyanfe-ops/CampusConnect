package cm.uy1.campusconnect.student.admission;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import cm.uy1.campusconnect.student.domain.Gender;
import cm.uy1.campusconnect.student.domain.Level;
import cm.uy1.campusconnect.student.domain.Student;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Demande d'admission déposée par un candidat qui n'a pas encore de matricule. */
@Entity
@Table(name = "admissions")
public class Admission {

    @Id
    private UUID id;

    @Column(name = "code_hash", nullable = false, unique = true, length = 64, updatable = false)
    private String codeHash;

    @Column(name = "first_name", nullable = false, length = 80)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 80)
    private String lastName;

    @Column(name = "personal_email", nullable = false, length = 150)
    private String personalEmail;

    @Column(length = 20)
    private String phone;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING)
    @Column(length = 1, columnDefinition = "VARCHAR(1)")
    private Gender gender;

    @Column(name = "previous_diploma", nullable = false, length = 120)
    private String previousDiploma;

    @Column(name = "previous_institution", nullable = false, length = 150)
    private String previousInstitution;

    @Column(name = "graduation_year", nullable = false)
    private int graduationYear;

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal average;

    @Column(nullable = false, length = 100)
    private String program;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private Level level;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AdmissionStatus status;

    @Column(name = "decision_reason", length = 500)
    private String decisionReason;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "decided_by")
    private UUID decidedBy;

    @Column(name = "student_id")
    private UUID studentId;

    @Column(length = 20)
    private String matricule;

    @Column(name = "institutional_email", length = 150)
    private String institutionalEmail;

    @Version
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Admission() {
    }

    public Admission(String codeHash, AdmissionDtos.ApplyRequest request, Instant now) {
        this.id = UUID.randomUUID();
        this.codeHash = codeHash;
        this.firstName = request.firstName().trim();
        this.lastName = request.lastName().trim();
        this.personalEmail = request.email().trim().toLowerCase();
        this.phone = request.phone();
        this.dateOfBirth = request.dateOfBirth();
        this.gender = request.gender();
        this.previousDiploma = request.previousDiploma().trim();
        this.previousInstitution = request.previousInstitution().trim();
        this.graduationYear = request.graduationYear();
        this.average = request.average();
        this.program = request.program().trim();
        this.level = request.level();
        this.status = AdmissionStatus.PENDING;
        this.createdAt = now;
    }

    public boolean isPending() {
        return status == AdmissionStatus.PENDING;
    }

    public void accept(Student student, UUID admin, Instant now) {
        this.status = AdmissionStatus.ACCEPTED;
        this.studentId = student.getId();
        this.matricule = student.getMatricule();
        this.institutionalEmail = student.getEmail();
        this.decisionReason = null;
        this.decidedBy = admin;
        this.decidedAt = now;
    }

    public void reject(String reason, UUID admin, Instant now) {
        this.status = AdmissionStatus.REJECTED;
        this.decisionReason = reason.trim();
        this.decidedBy = admin;
        this.decidedAt = now;
    }

    public UUID getId() { return id; }
    public String getCodeHash() { return codeHash; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getPersonalEmail() { return personalEmail; }
    public String getPhone() { return phone; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public Gender getGender() { return gender; }
    public String getPreviousDiploma() { return previousDiploma; }
    public String getPreviousInstitution() { return previousInstitution; }
    public int getGraduationYear() { return graduationYear; }
    public BigDecimal getAverage() { return average; }
    public String getProgram() { return program; }
    public Level getLevel() { return level; }
    public AdmissionStatus getStatus() { return status; }
    public String getDecisionReason() { return decisionReason; }
    public Instant getDecidedAt() { return decidedAt; }
    public String getMatricule() { return matricule; }
    public String getInstitutionalEmail() { return institutionalEmail; }
    public Instant getCreatedAt() { return createdAt; }
}
