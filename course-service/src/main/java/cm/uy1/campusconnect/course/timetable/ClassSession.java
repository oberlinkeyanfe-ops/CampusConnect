package cm.uy1.campusconnect.course.timetable;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

import cm.uy1.campusconnect.course.domain.Course;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Séance hebdomadaire d'un cours : une salle, un jour, un créneau.
 *
 * <p>L'enseignant et le semestre ne sont pas recopiés ici : ils se lisent sur le cours.
 */
@Entity
@Table(name = "class_sessions")
public class ClassSession {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week", nullable = false, length = 9)
    private DayOfWeek dayOfWeek;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "session_type", nullable = false, length = 2)
    private SessionType type;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ClassSession() {
    }

    public ClassSession(Course course, Room room, DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime,
                        SessionType type, Instant now) {
        this.id = UUID.randomUUID();
        this.course = course;
        this.createdAt = now;
        reschedule(room, dayOfWeek, startTime, endTime, type);
    }

    public void reschedule(Room room, DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime, SessionType type) {
        this.room = room;
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
        this.type = type;
    }

    public UUID getId() {
        return id;
    }

    public Course getCourse() {
        return course;
    }

    public Room getRoom() {
        return room;
    }

    public DayOfWeek getDayOfWeek() {
        return dayOfWeek;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public SessionType getType() {
        return type;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
