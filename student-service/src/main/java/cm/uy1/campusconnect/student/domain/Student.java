package cm.uy1.campusconnect.student.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "students")
public class Student {

    @Id
    private UUID id;

    /** Identifiant du compte dans auth-service (null si le profil a ete cree sans compte). */
    @Column(name = "user_id", unique = true)
    private UUID userId;

    @Column(nullable = false, unique = true, length = 20)
    private String matricule;

    @Column(name = "first_name", nullable = false, length = 80)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 80)
    private String lastName;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(length = 20)
    private String phone;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING)
    @Column(length = 1, columnDefinition = "VARCHAR(1)")
    private Gender gender;

    @Column(length = 100)
    private String program;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private Level level;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StudentStatus status;

    /** Jeton aleatoire encode dans le QR code : il ne revele ni l'identifiant interne ni le matricule. */
    @Column(length = 120)
    private String headline;

    @Column(length = 1000)
    private String bio;

    @ElementCollection
    @CollectionTable(name = "student_skills", joinColumns = @JoinColumn(name = "student_id"))
    @OrderColumn(name = "position")
    @Column(name = "skill", length = 40, nullable = false)
    private List<String> skills = new ArrayList<>();

    @Column(name = "public_token", nullable = false, unique = true, updatable = false)
    private UUID publicToken;

    @Version
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Date du dernier dépôt de photo ; nul tant que l'étudiant n'en a pas. */
    @Column(name = "photo_updated_at")
    private Instant photoUpdatedAt;

    protected Student() {
    }

    public Student(String matricule, String firstName, String lastName, String email, Level level) {
        this.id = UUID.randomUUID();
        this.matricule = matricule;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.level = level;
        this.status = StudentStatus.ACTIVE;
        this.publicToken = UUID.randomUUID();
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Instant getPhotoUpdatedAt() {
        return photoUpdatedAt;
    }

    /** Appelé au dépôt (date du dépôt) ou au retrait (nul) de la photo. */
    public void markPhoto(Instant when) {
        this.photoUpdatedAt = when;
    }

    /** Partie du profil geree par l'etudiant lui-meme. */
    public void describe(String headline, String bio, List<String> skills) {
        this.headline = headline;
        this.bio = bio;
        this.skills.clear();
        this.skills.addAll(skills);
    }

    public String getHeadline() {
        return headline;
    }

    public String getBio() {
        return bio;
    }

    public List<String> getSkills() {
        return List.copyOf(skills);
    }

    public boolean belongsTo(UUID accountId) {
        return userId != null && userId.equals(accountId);
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public String getMatricule() {
        return matricule;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public Gender getGender() {
        return gender;
    }

    public void setGender(Gender gender) {
        this.gender = gender;
    }

    public String getProgram() {
        return program;
    }

    public void setProgram(String program) {
        this.program = program;
    }

    public Level getLevel() {
        return level;
    }

    public void setLevel(Level level) {
        this.level = level;
    }

    public StudentStatus getStatus() {
        return status;
    }

    public void setStatus(StudentStatus status) {
        this.status = status;
    }

    public UUID getPublicToken() {
        return publicToken;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
