package cm.uy1.campusconnect.enrollment.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.json.JsonMapper;

class OutboxEventTest {

    @Test
    void lifecycleFromCreationToPublication() {
        UUID aggregate = UUID.randomUUID();
        OutboxEvent event = new OutboxEvent(aggregate, EnrollmentEvent.CREATED, "{}");
        event.prePersist();

        assertThat(event.getId()).isNotNull();
        assertThat(event.getAggregateId()).isEqualTo(aggregate);
        assertThat(event.getCreatedAt()).isNotNull();
        assertThat(event.getPublishedAt()).isNull();

        event.recordFailure("broker indisponible");
        assertThat(event.getAttempts()).isEqualTo(1);
        assertThat(event.getLastError()).isEqualTo("broker indisponible");

        event.markPublished();
        assertThat(event.getPublishedAt()).isNotNull();
        assertThat(event.getLastError()).isNull();
    }

    @Test
    void unserializablePayloadIsRejected() {
        OutboxService service = new OutboxService(mock(OutboxEventRepository.class), JsonMapper.builder().build());

        assertThatThrownBy(() -> service.save(UUID.randomUUID(), EnrollmentEvent.CREATED, new Object()))
                .isInstanceOf(IllegalStateException.class);
    }
}
