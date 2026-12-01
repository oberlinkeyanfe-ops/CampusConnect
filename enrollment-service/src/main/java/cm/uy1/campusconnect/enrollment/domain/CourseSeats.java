package cm.uy1.campusconnect.enrollment.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Compteur de places d'un cours. Il n'est modifie que par des requetes SQL conditionnelles
 * (voir CourseSeatsRepository) : c'est la base qui garantit qu'on ne depasse jamais la capacite.
 */
@Entity
@Table(name = "course_seats")
public class CourseSeats {

    @Id
    @Column(name = "course_id")
    private UUID courseId;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false)
    private int enrolled;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CourseSeats() {
    }

    public UUID getCourseId() {
        return courseId;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getEnrolled() {
        return enrolled;
    }
}
