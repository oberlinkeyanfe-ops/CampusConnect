package cm.uy1.campusconnect.enrollment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

import cm.uy1.campusconnect.enrollment.domain.Enrollment;
import cm.uy1.campusconnect.enrollment.outbox.EnrollmentEvent;
import cm.uy1.campusconnect.enrollment.outbox.OutboxEvent;
import cm.uy1.campusconnect.enrollment.outbox.OutboxEventRepository;
import cm.uy1.campusconnect.enrollment.outbox.OutboxRelay;
import cm.uy1.campusconnect.enrollment.outbox.OutboxService;
import cm.uy1.campusconnect.enrollment.outbox.RabbitEventPublisher;

/** Patron Outbox : enregistrement, publication confirmee par le broker, reprise apres echec. */
class OutboxTest {

    private final ObjectMapper json = JsonMapper.builder().findAndAddModules().build();

    private static OutboxEvent event(String type) {
        return new OutboxEvent(UUID.randomUUID(), type, "{\"enrollmentId\":\"" + UUID.randomUUID() + "\"}");
    }

    @Test
    void serviceSerializesPayload() {
        OutboxEventRepository repository = mock(OutboxEventRepository.class);
        OutboxService service = new OutboxService(repository, json);
        Enrollment e = new Enrollment(UUID.randomUUID(), UUID.randomUUID());
        e.activate("INF4057", "Architecture", "26CC00004", "Daniel", "d@uy1.cm", e.getStudentId(), Instant.now());

        service.save(e.getId(), EnrollmentEvent.CREATED, EnrollmentEvent.of(e, Instant.parse("2026-12-01T10:00:00Z")));

        ArgumentCaptor<OutboxEvent> saved = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getEventType()).isEqualTo("enrollment.created");
        assertThat(saved.getValue().getAggregateId()).isEqualTo(e.getId());
        assertThat(saved.getValue().getPayload()).contains("\"courseCode\":\"INF4057\"").contains("d@uy1.cm");
    }

    @Test
    void relayMarksPublishedEventsAndRecordsFailures() throws Exception {
        OutboxEventRepository repository = mock(OutboxEventRepository.class);
        RabbitEventPublisher publisher = mock(RabbitEventPublisher.class);
        OutboxEvent ok = event(EnrollmentEvent.CREATED);
        OutboxEvent ko = event(EnrollmentEvent.CANCELLED);
        when(repository.lockPendingEvents(50, 20)).thenReturn(List.of(ok, ko));
        doThrow(new IllegalStateException("broker indisponible")).when(publisher).publish(ko);

        int published = new OutboxRelay(repository, publisher, 50, 20).publishPendingEvents();

        assertThat(published).isEqualTo(1);
        assertThat(ok.getPublishedAt()).isNotNull();
        assertThat(ko.getPublishedAt()).isNull();
        assertThat(ko.getAttempts()).isEqualTo(1);
        assertThat(ko.getLastError()).isEqualTo("broker indisponible");
    }

    @Test
    void relayStopsWhenInterrupted() throws Exception {
        OutboxEventRepository repository = mock(OutboxEventRepository.class);
        RabbitEventPublisher publisher = mock(RabbitEventPublisher.class);
        OutboxEvent first = event(EnrollmentEvent.CREATED);
        OutboxEvent second = event(EnrollmentEvent.CREATED);
        when(repository.lockPendingEvents(10, 5)).thenReturn(List.of(first, second));
        doThrow(new InterruptedException()).when(publisher).publish(first);

        assertThat(new OutboxRelay(repository, publisher, 10, 5).publishPendingEvents()).isZero();
        assertThat(Thread.interrupted()).isTrue();
        verify(publisher, never()).publish(second);
        assertThat(first.getAttempts()).isEqualTo(1);
    }

    @Test
    void publisherSendsWithEventTypeAsRoutingKeyAndWaitsForAck() throws Exception {
        RabbitTemplate template = mock(RabbitTemplate.class);
        OutboxEvent event = event(EnrollmentEvent.CREATED);
        doAnswer(invocation -> {
            MessagePostProcessor processor = invocation.getArgument(3);
            Message message = processor.postProcessMessage(new Message(new byte[0], new MessageProperties()));
            assertThat(message.getMessageProperties().getMessageId()).isEqualTo(event.getId().toString());
            CorrelationData correlation = invocation.getArgument(4);
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(template).convertAndSend(eq("campus.events"), eq("enrollment.created"), any(JsonNode.class),
                any(MessagePostProcessor.class), any(CorrelationData.class));

        new RabbitEventPublisher(template, json, "campus.events").publish(event);

        verify(template).convertAndSend(eq("campus.events"), eq("enrollment.created"), any(JsonNode.class),
                any(MessagePostProcessor.class), any(CorrelationData.class));
    }

    @Test
    void publisherFailsOnNackUnroutableOrUnknownType() throws Exception {
        RabbitTemplate nacking = mock(RabbitTemplate.class);
        doAnswer(invocation -> {
            ((CorrelationData) invocation.getArgument(4)).getFuture().complete(new CorrelationData.Confirm(false, "plein"));
            return null;
        }).when(nacking).convertAndSend(any(String.class), any(String.class), any(Object.class),
                any(MessagePostProcessor.class), any(CorrelationData.class));
        assertThatThrownBy(() -> new RabbitEventPublisher(nacking, json, "campus.events")
                .publish(event(EnrollmentEvent.CREATED)))
                .hasMessageContaining("plein");

        RabbitTemplate unroutable = mock(RabbitTemplate.class);
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(4);
            correlation.setReturned(new ReturnedMessage(new Message(new byte[0]), 312, "NO_ROUTE",
                    "campus.events", "enrollment.cancelled"));
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(unroutable).convertAndSend(any(String.class), any(String.class), any(Object.class),
                any(MessagePostProcessor.class), any(CorrelationData.class));
        assertThatThrownBy(() -> new RabbitEventPublisher(unroutable, json, "campus.events")
                .publish(event(EnrollmentEvent.CANCELLED)))
                .hasMessageContaining("NO_ROUTE");

        assertThatThrownBy(() -> new RabbitEventPublisher(mock(RabbitTemplate.class), json, "campus.events")
                .publish(event("payment.done")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
