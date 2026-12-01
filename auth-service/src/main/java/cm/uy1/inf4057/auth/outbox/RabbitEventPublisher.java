package cm.uy1.inf4057.auth.outbox;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class RabbitEventPublisher {

    private static final String EXCHANGE = "campus.events";
    private static final String ROUTING_KEY = "user.registered";

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public RabbitEventPublisher(
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    public void publish(OutboxEvent event) throws Exception {
        if (!"user.registered".equals(event.getEventType())) {
            throw new IllegalArgumentException(
                    "Type d'événement non pris en charge : "
                            + event.getEventType()
            );
        }

        JsonNode payload = objectMapper.readTree(event.getPayload());

        CorrelationData correlationData =
                new CorrelationData(UUID.randomUUID().toString());

        rabbitTemplate.convertAndSend(
                EXCHANGE,
                ROUTING_KEY,
                payload,
                correlationData
        );

        CorrelationData.Confirm confirm = correlationData
                .getFuture()
                .get(10, TimeUnit.SECONDS);

        if (!confirm.isAck()) {
            throw new IllegalStateException(
                    "RabbitMQ a refusé le message : " + confirm.getReason()
            );
        }

        if (correlationData.getReturned() != null) {
            throw new IllegalStateException(
                    "Message non routé par RabbitMQ : "
                            + correlationData.getReturned().getReplyText()
            );
        }
    }
}
