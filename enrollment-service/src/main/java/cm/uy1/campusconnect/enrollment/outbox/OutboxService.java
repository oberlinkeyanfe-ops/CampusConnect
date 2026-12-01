package cm.uy1.campusconnect.enrollment.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class OutboxService {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxService(
            OutboxEventRepository repository,
            ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    public void save(UUID aggregateId, String eventType, Object payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);

            repository.save(
                    new OutboxEvent(aggregateId, eventType, json)
            );
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Impossible de créer l'événement Outbox",
                    exception
            );
        }
    }
}
