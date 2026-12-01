package cm.uy1.campusconnect.enrollment.outbox;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Evenements en attente, verrouilles pour cette instance : SKIP LOCKED permet a plusieurs
     * replicas de publier en parallele sans jamais envoyer deux fois le meme evenement.
     */
    @Query(value = """
            SELECT *
              FROM outbox_events
             WHERE published_at IS NULL AND attempts < :maxAttempts
             ORDER BY created_at ASC
             LIMIT :batchSize
               FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEvent> lockPendingEvents(@Param("batchSize") int batchSize, @Param("maxAttempts") int maxAttempts);
}
