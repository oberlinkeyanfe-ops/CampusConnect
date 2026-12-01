package cm.uy1.campusconnect.course.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Agregat racine du contexte "Offre de formation". */
@Entity
@Table(name = "courses")
public class Course {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false)
    private int credits;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private Semester semester;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private Level level;

    @Column(length = 100)
    private String program;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "lecturer_id")
    private UUID lecturerId;

    @Column(name = "lecturer_name", length = 150)
    private String lecturerName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CourseStatus status;

    @Version
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Course() {
    }

    public Course(String code, String title, String description, int credits, Semester semester, Level level,
                  String program, int capacity, Instant now) {
        this.id = UUID.randomUUID();
        this.code = code;
        this.status = CourseStatus.ACTIVE;
        this.createdAt = now;
        update(title, description, credits, semester, level, program, capacity, CourseStatus.ACTIVE, now);
    }

    public void update(String title, String description, int credits, Semester semester, Level level,
                       String program, int capacity, CourseStatus status, Instant now) {
        this.title = title;
        this.description = description;
        this.credits = credits;
        this.semester = semester;
        this.level = level;
        this.program = program;
        this.capacity = capacity;
        this.status = status;
        this.updatedAt = now;
    }

    public void assignLecturer(UUID lecturerId, String lecturerName, Instant now) {
        this.lecturerId = lecturerId;
        this.lecturerName = lecturerName;
        this.updatedAt = now;
    }

    public void unassignLecturer(Instant now) {
        assignLecturer(null, null, now);
    }

    public boolean isTaughtBy(UUID userId) {
        return lecturerId != null && lecturerId.equals(userId);
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public int getCredits() {
        return credits;
    }

    public Semester getSemester() {
        return semester;
    }

    public Level getLevel() {
        return level;
    }

    public String getProgram() {
        return program;
    }

    public int getCapacity() {
        return capacity;
    }

    public UUID getLecturerId() {
        return lecturerId;
    }

    public String getLecturerName() {
        return lecturerName;
    }

    public CourseStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
