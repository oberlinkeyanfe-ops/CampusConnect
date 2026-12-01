package cm.uy1.campusconnect.enrollment.outbox;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Patron Outbox : l'inscription et son evenement sont enregistres dans la meme transaction,
 * puis ce relais publie les evenements en attente. Aucun evenement n'est perdu si RabbitMQ
 * est momentanement indisponible : il est republie au passage suivant.
 */
@Component
@ConditionalOnProperty(name = "outbox.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository repository;
    private final RabbitEventPublisher publisher;
    private final int batchSize;
    private final int maxAttempts;

    public OutboxRelay(OutboxEventRepository repository, RabbitEventPublisher publisher,
                       @Value("${outbox.batch-size:50}") int batchSize,
                       @Value("${outbox.max-attempts:20}") int maxAttempts) {
        this.repository = repository;
        this.publisher = publisher;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
    }

    @Scheduled(fixedDelayString = "${outbox.poll-delay-ms:1000}")
    @Transactional
    public int publishPendingEvents() {
        List<OutboxEvent> events = repository.lockPendingEvents(batchSize, maxAttempts);
        int published = 0;
        for (OutboxEvent event : events) {
            try {
                publisher.publish(event);
                event.markPublished();
                published++;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                event.recordFailure("interrompu");
                break;
            } catch (Exception e) {
                event.recordFailure(e.getMessage());
                log.warn("Echec de publication de l'evenement {} ({}), tentative {} : {}",
                        event.getId(), event.getEventType(), event.getAttempts(), e.getMessage());
            }
        }
        return published;
    }
}
