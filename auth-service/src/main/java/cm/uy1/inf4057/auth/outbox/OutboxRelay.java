package cm.uy1.inf4057.auth.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class OutboxRelay {

    private static final Logger log =
            LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository repository;
    private final RabbitEventPublisher publisher;

    @Value("${outbox.batch-size:20}")
    private int batchSize;

    public OutboxRelay(
            OutboxEventRepository repository,
            RabbitEventPublisher publisher) {
        this.repository = repository;
        this.publisher = publisher;
    }

    @Scheduled(fixedDelayString = "${outbox.poll-delay-ms:2000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> events =
                repository.lockPendingEvents(batchSize);

        for (OutboxEvent event : events) {
            try {
                publisher.publish(event);
                event.markPublished();

                log.info(
                        "Événement Outbox publié : id={}, type={}",
                        event.getId(),
                        event.getEventType()
                );
            } catch (Exception exception) {
                event.recordFailure(exception.getMessage());

                log.error(
                        "Échec publication Outbox : id={}, tentative={}",
                        event.getId(),
                        event.getAttempts(),
                        exception
                );
            }
        }
    }
}
