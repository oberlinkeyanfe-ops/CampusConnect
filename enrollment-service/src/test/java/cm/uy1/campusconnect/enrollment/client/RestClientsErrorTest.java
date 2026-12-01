package cm.uy1.campusconnect.enrollment.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

import com.sun.net.httpserver.HttpServer;

import cm.uy1.campusconnect.enrollment.config.ClientsProperties;
import cm.uy1.campusconnect.enrollment.exception.ApiException;

/** Traduction des pannes des services distants (vrai serveur HTTP local, sans Docker). */
class RestClientsErrorTest {

    private HttpServer server;
    private final AtomicInteger status = new AtomicInteger(200);
    private final AtomicReference<String> body = new AtomicReference<>("{}");
    private final AtomicReference<String> authorization = new AtomicReference<>();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes = body.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status.get(), bytes.length == 0 ? -1 : bytes.length);
            if (bytes.length > 0) {
                exchange.getResponseBody().write(bytes);
            }
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private ClientsProperties properties(String url) {
        return new ClientsProperties(new ClientsProperties.Endpoint(url), new ClientsProperties.Endpoint(url),
                Duration.ofSeconds(1), Duration.ofSeconds(2));
    }

    private String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Test
    void tokenIsRelayedAndAdminLookupUsesAccountId() {
        UUID userId = UUID.randomUUID();
        body.set("""
                {"id":"%s","userId":"%s","matricule":"26CC00001","firstName":"Aline","lastName":"Mbarga",
                 "email":"aline@uy1.cm","status":"ACTIVE","phone":"+237 690000000"}""".formatted(UUID.randomUUID(), userId));

        StudentProfile profile = new StudentClient(RestClient.builder(), properties(url())).byUserId(userId, "abc");

        assertThat(authorization.get()).isEqualTo("Bearer abc");
        assertThat(profile.userId()).isEqualTo(userId);
        assertThat(profile.fullName()).isEqualTo("Aline Mbarga");
        assertThat(profile.isActive()).isTrue();
    }

    @Test
    @SuppressWarnings("unchecked")
    void springConstructorsUseTheProvidedBuilder() {
        body.set("""
                {"id":"%s","code":"INF4057","title":"Architecture","capacity":120,"status":"ACTIVE"}"""
                .formatted(UUID.randomUUID()));
        org.springframework.beans.factory.ObjectProvider<RestClient.Builder> provider =
                org.mockito.Mockito.mock(org.springframework.beans.factory.ObjectProvider.class);
        org.mockito.Mockito.when(provider.getObject()).thenAnswer(i -> RestClient.builder());

        assertThat(new CourseClient(provider, properties(url())).get(UUID.randomUUID(), "abc").capacity()).isEqualTo(120);
        assertThat(new StudentClient(provider, properties(url()))).isNotNull();
    }

    @Test
    void missingStudentProfileAndCourseAreBusinessErrors() {
        status.set(404);
        body.set("{\"code\":\"STUDENT_NOT_FOUND\"}");

        assertThatThrownBy(() -> new StudentClient(RestClient.builder(), properties(url())).me("abc"))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("STUDENT_PROFILE_NOT_FOUND");
        assertThatThrownBy(() -> new CourseClient(RestClient.builder(), properties(url())).get(UUID.randomUUID(), "abc"))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("COURSE_NOT_FOUND");
    }

    @Test
    void refusedTokenBecomesForbidden() {
        status.set(403);
        assertThatThrownBy(() -> new StudentClient(RestClient.builder(), properties(url())).me("abc"))
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        status.set(401);
        assertThatThrownBy(() -> new CourseClient(RestClient.builder(), properties(url())).get(UUID.randomUUID(), "abc"))
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void serverErrorsEmptyBodiesAndDownServicesBecomeServiceUnavailable() throws IOException {
        status.set(500);
        assertThatThrownBy(() -> new CourseClient(RestClient.builder(), properties(url())).get(UUID.randomUUID(), "abc"))
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        status.set(200);
        body.set("");
        assertThatThrownBy(() -> new StudentClient(RestClient.builder(), properties(url())).me("abc"))
                .extracting(e -> ((ApiException) e).getCode()).isEqualTo("UPSTREAM_UNAVAILABLE");

        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        assertThatThrownBy(() -> new StudentClient(RestClient.builder(), properties("http://127.0.0.1:" + closedPort))
                .me("abc"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Service Etudiant");
    }
}
