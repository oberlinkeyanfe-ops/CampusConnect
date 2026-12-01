package cm.uy1.campusconnect.enrollment.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.web.client.RestClient;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import cm.uy1.campusconnect.enrollment.config.ClientsProperties;
import cm.uy1.campusconnect.enrollment.exception.ApiException;

/**
 * Contrat consommateur avec le Course Service (capacite et statut d'un cours).
 * Verifie cote fournisseur par CourseServicePactVerificationTest (module course-service).
 */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "course-service", pactVersion = PactSpecVersion.V3)
class CourseServicePactTest {

    static final String COURSE_ID = "c0000000-0000-4000-8000-000000000001";
    static final String UNKNOWN_ID = "c0000000-0000-4000-8000-0000000000ff";
    static final String BEARER = "Bearer [A-Za-z0-9._-]+";

    @Pact(consumer = "enrollment-service")
    RequestResponsePact existingCourse(PactDslWithProvider builder) {
        return builder
                .given("le cours " + COURSE_ID + " existe et accepte des inscriptions")
                .uponReceiving("la capacite et le statut d'un cours")
                .path("/api/courses/" + COURSE_ID)
                .method("GET")
                .matchHeader("Authorization", BEARER, "Bearer jeton-etudiant")
                .willRespondWith()
                .status(200)
                .body(new PactDslJsonBody()
                        .uuid("id", UUID.fromString(COURSE_ID))
                        .stringMatcher("code", "[A-Z0-9-]{3,20}", "INF4057")
                        .stringType("title", "Architecture logicielle et microservices")
                        .integerType("capacity", 120)
                        .stringMatcher("status", "ACTIVE|ARCHIVED", "ACTIVE"))
                .toPact();
    }

    @Pact(consumer = "enrollment-service")
    RequestResponsePact unknownCourse(PactDslWithProvider builder) {
        return builder
                .given("le cours " + UNKNOWN_ID + " n'existe pas")
                .uponReceiving("un cours inconnu")
                .path("/api/courses/" + UNKNOWN_ID)
                .method("GET")
                .matchHeader("Authorization", BEARER, "Bearer jeton-etudiant")
                .willRespondWith()
                .status(404)
                .toPact();
    }

    private static CourseClient client(MockServer server) {
        ClientsProperties.Endpoint endpoint = new ClientsProperties.Endpoint(server.getUrl());
        return new CourseClient(RestClient.builder(),
                new ClientsProperties(endpoint, endpoint, Duration.ofSeconds(2), Duration.ofSeconds(5)));
    }

    @Test
    @PactTestFor(pactMethod = "existingCourse")
    void readsCapacityAndStatus(MockServer server) {
        CourseInfo course = client(server).get(UUID.fromString(COURSE_ID), "jeton-etudiant");

        assertThat(course.code()).isEqualTo("INF4057");
        assertThat(course.capacity()).isEqualTo(120);
        assertThat(course.isOpen()).isTrue();
    }

    @Test
    @PactTestFor(pactMethod = "unknownCourse")
    void unknownCourseIsNotFound(MockServer server) {
        assertThatThrownBy(() -> client(server).get(UUID.fromString(UNKNOWN_ID), "jeton-etudiant"))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("COURSE_NOT_FOUND");
    }
}
