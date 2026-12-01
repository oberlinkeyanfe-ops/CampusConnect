package cm.uy1.campusconnect.enrollment.outbox;

import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Publie un evenement de l'outbox sur RabbitMQ et attend l'accuse de reception du broker.
 * La cle de routage est le type d'evenement (enrollment.created, enrollment.cancelled).
 */
@Service
public class RabbitEventPublisher {

    static final Set<String> SUPPORTED = Set.of(EnrollmentEvent.CREATED, EnrollmentEvent.CANCELLED);

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final String exchange;

    public RabbitEventPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper,
                                @Value("${messaging.exchange}") String exchange) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.exchange = exchange;
    }

    public void publish(OutboxEvent event) throws Exception {
        if (!SUPPORTED.contains(event.getEventType())) {
            throw new IllegalArgumentException("Type d'evenement non pris en charge : " + event.getEventType());
        }
        JsonNode payload = objectMapper.readTree(event.getPayload());
        CorrelationData correlation = new CorrelationData(event.getId().toString());

        rabbitTemplate.convertAndSend(exchange, event.getEventType(), payload, message -> {
            message.getMessageProperties().setMessageId(event.getId().toString());
            return message;
        }, correlation);

        CorrelationData.Confirm confirm = correlation.getFuture().get(10, TimeUnit.SECONDS);
        if (!confirm.isAck()) {
            throw new IllegalStateException("RabbitMQ a refuse le message : " + confirm.getReason());
        }
        if (correlation.getReturned() != null) {
            throw new IllegalStateException("Message non route par RabbitMQ : "
                    + correlation.getReturned().getReplyText());
        }
    }
}
