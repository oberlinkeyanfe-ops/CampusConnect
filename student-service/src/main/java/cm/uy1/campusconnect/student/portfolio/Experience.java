package cm.uy1.campusconnect.student.portfolio;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/** Element du parcours d'un etudiant : projet, stage, emploi, vie associative, certification ou concours. */
@Entity
@Table(name = "student_experiences")
public class Experience {

    @Id
    private UUID id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private UUID studentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExperienceType type;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(length = 120)
    private String organization;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(length = 600)
    private String description;

    @Column(length = 200)
    private String link;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Experience() {
    }

    public Experience(UUID studentId) {
        this.id = UUID.randomUUID();
        this.studentId = studentId;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public void apply(ExperienceType type, String title, String organization, LocalDate startDate, LocalDate endDate,
                      String description, String link) {
        this.type = type;
        this.title = title;
        this.organization = organization;
        this.startDate = startDate;
        this.endDate = endDate;
        this.description = description;
        this.link = link;
    }

    public UUID getId() { return id; }
    public UUID getStudentId() { return studentId; }
    public ExperienceType getType() { return type; }
    public String getTitle() { return title; }
    public String getOrganization() { return organization; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public String getDescription() { return description; }
    public String getLink() { return link; }
}
