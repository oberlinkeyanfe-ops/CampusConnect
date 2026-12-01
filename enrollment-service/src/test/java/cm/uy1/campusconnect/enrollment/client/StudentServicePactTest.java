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
 * Contrat consommateur avec le Student Service : si celui-ci renomme ou retire un champ utilise
 * ici (status, matricule, email...), la verification du contrat de son cote echoue avant la mise
 * en production. Contrat genere : contracts/pacts/enrollment-service-student-service.json.
 */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "student-service", pactVersion = PactSpecVersion.V3)
class StudentServicePactTest {

    static final String USER_ID = "10000000-0000-4000-8000-000000000001";
    static final String BEARER = "Bearer [A-Za-z0-9._-]+";

    static PactDslJsonBody studentBody() {
        return new PactDslJsonBody()
                .uuid("id", UUID.fromString("a0000000-0000-4000-8000-000000000001"))
                .uuid("userId", UUID.fromString(USER_ID))
                .stringMatcher("matricule", "\\d{2}CC\\d{5}", "26CC00001")
                .stringType("firstName", "Aline")
                .stringType("lastName", "Mbarga")
                .stringType("email", "aline.mbarga@etu.campusconnect.cm")
                .stringMatcher("status", "ACTIVE|SUSPENDED|GRADUATED|WITHDRAWN", "ACTIVE");
    }

    @Pact(consumer = "enrollment-service")
    RequestResponsePact ownProfile(PactDslWithProvider builder) {
        return builder
                .given("un etudiant actif est rattache au compte " + USER_ID)
                .uponReceiving("le dossier de l'etudiant connecte")
                .path("/api/students/me")
                .method("GET")
                .matchHeader("Authorization", BEARER, "Bearer jeton-etudiant")
                .willRespondWith()
                .status(200)
                .body(studentBody())
                .toPact();
    }

    @Pact(consumer = "enrollment-service")
    RequestResponsePact profileByAccount(PactDslWithProvider builder) {
        return builder
                .given("un etudiant actif est rattache au compte " + USER_ID)
                .uponReceiving("le dossier d'un etudiant demande par la scolarite")
                .path("/api/students/by-user/" + USER_ID)
                .method("GET")
                .matchHeader("Authorization", BEARER, "Bearer jeton-admin")
                .willRespondWith()
                .status(200)
                .body(studentBody())
                .toPact();
    }

    @Pact(consumer = "enrollment-service")
    RequestResponsePact noProfile(PactDslWithProvider builder) {
        return builder
                .given("aucun dossier etudiant n'est rattache au compte connecte")
                .uponReceiving("le dossier d'un compte sans dossier etudiant")
                .path("/api/students/me")
                .method("GET")
                .matchHeader("Authorization", BEARER, "Bearer jeton-etudiant")
                .willRespondWith()
                .status(404)
                .toPact();
    }

    private static StudentClient client(MockServer server) {
        ClientsProperties.Endpoint endpoint = new ClientsProperties.Endpoint(server.getUrl());
        return new StudentClient(RestClient.builder(),
                new ClientsProperties(endpoint, endpoint, Duration.ofSeconds(2), Duration.ofSeconds(5)));
    }

    @Test
    @PactTestFor(pactMethod = "ownProfile")
    void readsOwnProfile(MockServer server) {
        StudentProfile profile = client(server).me("jeton-etudiant");

        assertThat(profile.userId()).isEqualTo(UUID.fromString(USER_ID));
        assertThat(profile.matricule()).isEqualTo("26CC00001");
        assertThat(profile.fullName()).isEqualTo("Aline Mbarga");
        assertThat(profile.isActive()).isTrue();
    }

    @Test
    @PactTestFor(pactMethod = "profileByAccount")
    void readsProfileByAccountId(MockServer server) {
        assertThat(client(server).byUserId(UUID.fromString(USER_ID), "jeton-admin").email())
                .isEqualTo("aline.mbarga@etu.campusconnect.cm");
    }

    @Test
    @PactTestFor(pactMethod = "noProfile")
    void accountWithoutProfile(MockServer server) {
        assertThatThrownBy(() -> client(server).me("jeton-etudiant"))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("STUDENT_PROFILE_NOT_FOUND");
    }
}
