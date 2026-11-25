package cm.uy1.campusconnect.student.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import cm.uy1.campusconnect.student.messaging.UserRegisteredMessage;
import cm.uy1.campusconnect.student.repository.StudentRepository;

@SpringBootTest
@AutoConfigureMockMvc
class StudentApiIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("student_db");

    @ServiceConnection
    static final RabbitMQContainer RABBIT = new RabbitMQContainer("rabbitmq:3.13-management-alpine");

    static {
        POSTGRES.start();
        RABBIT.start();
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private StudentRepository repository;
    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Test
    void studentProfileIsCreatedFromRegistrationEvent() throws Exception {
        UUID userId = UUID.randomUUID();
        String email = "event." + userId.toString().substring(0, 8) + "@uy1.cm";

        rabbitTemplate.convertAndSend("campus.events", "user.registered",
                new UserRegisteredMessage(userId, email, "Brice", "Kamga", "STUDENT", Instant.now()));

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                assertThat(repository.findByUserId(userId)).isPresent());

        mvc.perform(get("/api/students/me").with(student(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.level").value("L1"))
                .andExpect(jsonPath("$.matricule").value(org.hamcrest.Matchers.startsWith("26CC")));

        // Un second message identique (redelivery) ne cree pas de doublon
        rabbitTemplate.convertAndSend("campus.events", "user.registered",
                new UserRegisteredMessage(userId, email, "Brice", "Kamga", "STUDENT", Instant.now()));
        Thread.sleep(1500);
        assertThat(repository.findAll().stream().filter(s -> userId.equals(s.getUserId())).count()).isEqualTo(1);
    }

    @Test
    void lecturerAccountsDoNotGetStudentProfile() throws Exception {
        UUID userId = UUID.randomUUID();
        rabbitTemplate.convertAndSend("campus.events", "user.registered",
                new UserRegisteredMessage(userId, "prof." + userId + "@uy1.cm", "Jean", "Mballa", "LECTURER", Instant.now()));
        Thread.sleep(1500);
        assertThat(repository.findByUserId(userId)).isEmpty();
    }

    @Test
    void adminManagesStudentsEndToEnd() throws Exception {
        String email = "admin.flow." + UUID.randomUUID().toString().substring(0, 8) + "@uy1.cm";
        Map<String, Object> create = new HashMap<>();
        create.put("firstName", "Clarisse");
        create.put("lastName", "Abena");
        create.put("email", email);
        create.put("phone", "+237 699000111");
        create.put("dateOfBirth", "2002-04-18");
        create.put("gender", "F");
        create.put("program", "Informatique");
        create.put("level", "M1");

        MvcResult created = mvc.perform(post("/api/students").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(create)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();
        JsonNode body = json.readTree(created.getResponse().getContentAsString());
        String id = body.get("id").asText();
        String matricule = body.get("matricule").asText();

        mvc.perform(post("/api/students").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(create)))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/students").param("q", "abena").param("level", "M1").with(lecturer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value(email));

        mvc.perform(get("/api/students/matricule/" + matricule.toLowerCase()).with(lecturer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));

        mvc.perform(get("/api/students/" + id).with(lecturer())).andExpect(status().isOk());

        Map<String, Object> update = new HashMap<>(create);
        update.remove("email");
        update.put("level", "M2");
        update.put("status", "ACTIVE");
        mvc.perform(put("/api/students/" + id).with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level").value("M2"));

        mvc.perform(get("/api/students/stats").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byLevel.M2").isNumber());

        mvc.perform(delete("/api/students/" + id).with(admin())).andExpect(status().isNoContent());
        mvc.perform(get("/api/students/" + id).with(admin())).andExpect(status().isNotFound());
    }

    @Test
    void accessRulesAreEnforced() throws Exception {
        UUID userId = UUID.randomUUID();
        mvc.perform(get("/api/students")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/students").with(student(userId))).andExpect(status().isForbidden());
        mvc.perform(post("/api/students").with(lecturer())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/students/me").with(student(userId))).andExpect(status().isNotFound());
        mvc.perform(get("/api/students/not-a-uuid").with(admin())).andExpect(status().isBadRequest());
    }

    @Test
    void studentReadsAndEditsOwnProfileOnly() throws Exception {
        UUID owner = UUID.randomUUID();
        rabbitTemplate.convertAndSend("campus.events", "user.registered",
                new UserRegisteredMessage(owner, "own." + owner.toString().substring(0, 8) + "@uy1.cm",
                        "Linda", "Essomba", "STUDENT", Instant.now()));
        await().atMost(Duration.ofSeconds(15)).until(() -> repository.findByUserId(owner).isPresent());
        String id = repository.findByUserId(owner).orElseThrow().getId().toString();

        mvc.perform(get("/api/students/" + id).with(student(owner))).andExpect(status().isOk());
        mvc.perform(get("/api/students/" + id).with(student(UUID.randomUUID()))).andExpect(status().isForbidden());

        mvc.perform(patch("/api/students/me").with(student(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"+237 677123456\",\"gender\":\"F\",\"dateOfBirth\":\"2004-01-10\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value("+237 677123456"));

        mvc.perform(patch("/api/students/me").with(student(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"phone\":\"abc\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.phone").exists());

        mvc.perform(get("/api/students/by-user/" + owner).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
    }

    private static RequestPostProcessor admin() {
        return token(UUID.randomUUID(), "ADMIN");
    }

    private static RequestPostProcessor lecturer() {
        return token(UUID.randomUUID(), "LECTURER");
    }

    private static RequestPostProcessor student(UUID userId) {
        return token(userId, "STUDENT");
    }

    private static RequestPostProcessor token(UUID subject, String role) {
        return jwt().jwt(j -> j.subject(subject.toString()).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
