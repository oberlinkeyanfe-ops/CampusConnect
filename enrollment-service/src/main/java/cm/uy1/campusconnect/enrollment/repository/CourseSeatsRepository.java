package cm.uy1.campusconnect.enrollment.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import cm.uy1.campusconnect.enrollment.domain.CourseSeats;

public interface CourseSeatsRepository extends JpaRepository<CourseSeats, UUID> {

    /** Cree le compteur du cours ou met a jour sa capacite (source : Service Cours). */
    @Modifying
    @Query(value = """
            INSERT INTO course_seats (course_id, capacity, enrolled, updated_at)
            VALUES (:courseId, :capacity, 0, CURRENT_TIMESTAMP)
            ON CONFLICT (course_id) DO UPDATE
               SET capacity = EXCLUDED.capacity, updated_at = CURRENT_TIMESTAMP
            """, nativeQuery = true)
    void upsertCapacity(@Param("courseId") UUID courseId, @Param("capacity") int capacity);

    /**
     * Reserve une place de facon atomique : 1 si une place a ete prise, 0 si le cours est complet.
     * Le verrou de ligne pose par l'UPDATE serialise les inscriptions simultanees au meme cours.
     */
    @Modifying
    @Query(value = """
            UPDATE course_seats SET enrolled = enrolled + 1, updated_at = CURRENT_TIMESTAMP
             WHERE course_id = :courseId AND enrolled < capacity
            """, nativeQuery = true)
    int tryReserve(@Param("courseId") UUID courseId);

    @Modifying
    @Query(value = """
            UPDATE course_seats SET enrolled = enrolled - 1, updated_at = CURRENT_TIMESTAMP
             WHERE course_id = :courseId AND enrolled > 0
            """, nativeQuery = true)
    int release(@Param("courseId") UUID courseId);
}
