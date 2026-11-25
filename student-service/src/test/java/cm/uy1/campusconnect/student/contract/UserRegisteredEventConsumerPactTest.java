package cm.uy1.campusconnect.student.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.annotations.Pact;
import au.com.dius.pact.core.model.messaging.Message;
import au.com.dius.pact.core.model.messaging.MessagePact;
import cm.uy1.campusconnect.student.messaging.UserRegisteredListener;
import cm.uy1.campusconnect.student.messaging.UserRegisteredMessage;
import cm.uy1.campusconnect.student.service.StudentService;

/**
 * Contrat consommateur : decrit le message user.registered dont student-service a besoin.
 * Le fichier genere (contracts/pacts) est ensuite verifie cote auth-service.
 * Si auth-service renomme ou supprime un de ces champs, sa build echoue.
 */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "auth-service", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class UserRegisteredEventConsumerPactTest {

    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Pact(consumer = "student-service")
    MessagePact studentRegistered(MessagePactBuilder builder) {
        PactDslJsonBody body = new PactDslJsonBody()
                .uuid("userId")
                .stringMatcher("email", "^[^@\\s]+@[^@\\s]+$", "awa.ngono@uy1.cm")
                .stringType("firstName", "Awa")
                .stringType("lastName", "Ngono")
                .stringMatcher("role", "STUDENT|LECTURER|ADMIN", "STUDENT")
                .stringMatcher("occurredAt", "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d{1,9})?Z$",
                        "2026-11-24T08:15:30.123456Z");
        return builder
                .expectsToReceive("a user registered event for a new student")
                .withContent(body)
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "studentRegistered")
    void consumesUserRegisteredEvent(List<Message> messages) throws Exception {
        UserRegisteredMessage message = mapper.readValue(messages.get(0).contentsAsBytes(), UserRegisteredMessage.class);

        StudentService service = mock(StudentService.class);
        when(service.createFromRegistration(any())).thenReturn(Optional.empty());
        new UserRegisteredListener(service).onUserRegistered(message);

        ArgumentCaptor<UserRegisteredMessage> captor = ArgumentCaptor.forClass(UserRegisteredMessage.class);
        verify(service).createFromRegistration(captor.capture());
        assertThat(captor.getValue().userId()).isNotNull();
        assertThat(captor.getValue().isStudent()).isTrue();
        assertThat(captor.getValue().occurredAt()).isNotNull();
    }
}
