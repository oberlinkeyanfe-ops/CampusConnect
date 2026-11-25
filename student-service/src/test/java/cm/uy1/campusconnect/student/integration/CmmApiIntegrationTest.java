package cm.uy1.campusconnect.student.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class CmmApiIntegrationTest {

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

    @Test
    void modelExposesFiveLevelsAndSeCourses() throws Exception {
        mvc.perform(get("/api/students/cmm/model").with(token(UUID.randomUUID(), "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.levels.length()").value(5))
                .andExpect(jsonPath("$.levels[0].keyProcessAreas.length()").value(0))
                .andExpect(jsonPath("$.courses[?(@.code=='INF4057')]").exists())
                .andExpect(jsonPath("$.satisfactionThreshold").value(60));
    }

    @Test
    void lecturerAssessesAndQrCodeLeadsToPublicProfile() throws Exception {
        UUID owner = UUID.randomUUID();
        JsonNode student = createStudent(owner);
        String id = student.get("id").asText();

        // Niveau 3 en architecture : niveaux 2 et 3 satisfaits, un seul domaine du niveau 4
        mvc.perform(put("/api/students/" + id + "/cmm/inf4057").with(token(UUID.randomUUID(), "LECTURER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "scores", Map.of("PLANNING", 80, "CONFIGURATION", 90, "REQUIREMENTS", 70,
                                        "METHOD", 65, "DOCUMENTATION", 72, "MEASUREMENT", 85, "QUALITY_CONTROL", 40),
                                "comment", "TP microservices : bonne architecture, pilotage a renforcer"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level").value(3))
                .andExpect(jsonPath("$.levelLabel").value("Défini"))
                .andExpect(jsonPath("$.progressToNextLevel").value(50));

        mvc.perform(put("/api/students/" + id + "/cmm/GL-TEST").with(token(UUID.randomUUID(), "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scores\":{\"PLANNING\":75,\"CONFIGURATION\":62,\"REQUIREMENTS\":61}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level").value(2));

        mvc.perform(get("/api/students/me/cmm").with(token(owner, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallLevel").value(2))
                .andExpect(jsonPath("$.averageLevel").value(2.5))
                .andExpect(jsonPath("$.courses.length()").value(2));

        String payload = mvc.perform(get("/api/students/" + id + "/qrcode/payload").with(token(owner, "STUDENT")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String publicToken = json.readTree(payload).get("token").asText();
        assertThat(json.readTree(payload).get("url").asText()).isEqualTo("http://localhost:3000/cmm/" + publicToken);

        mvc.perform(get("/api/students/public/cmm/" + publicToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.student.matricule").value(student.get("matricule").asText()))
                .andExpect(jsonPath("$.courses[0].courseCode").value("GL-TEST"));

        mvc.perform(get("/api/students/public/cmm/" + UUID.randomUUID())).andExpect(status().isNotFound());

        mvc.perform(get("/api/students/me/qrcode").with(token(owner, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));
        mvc.perform(get("/api/students/" + id + "/qrcode").param("size", "5000").with(token(UUID.randomUUID(), "ADMIN")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/students/" + id + "/cmm").with(token(UUID.randomUUID(), "LECTURER")))
                .andExpect(status().isOk());
    }

    @Test
    void assessmentRulesAreEnforced() throws Exception {
        UUID owner = UUID.randomUUID();
        String id = createStudent(owner).get("id").asText();

        mvc.perform(put("/api/students/" + id + "/cmm/INF4057").with(token(owner, "STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"scores\":{\"PLANNING\":100}}"))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/students/" + id + "/cmm/UNKNOWN").with(token(UUID.randomUUID(), "LECTURER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"scores\":{\"PLANNING\":100}}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"));

        mvc.perform(put("/api/students/" + id + "/cmm/INF4057").with(token(UUID.randomUUID(), "LECTURER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"scores\":{\"PLANNING\":150}}"))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/students/" + id + "/cmm").with(token(UUID.randomUUID(), "STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/students/" + id + "/qrcode").with(token(UUID.randomUUID(), "STUDENT")))
                .andExpect(status().isForbidden());
    }

    private JsonNode createStudent(UUID owner) throws Exception {
        String email = "cmm." + owner.toString().substring(0, 8) + "@uy1.cm";
        String body = mvc.perform(post("/api/students").with(token(UUID.randomUUID(), "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("userId", owner, "firstName", "Ines",
                                "lastName", "Tchoupo", "email", email, "level", "M1", "program", "Genie Logiciel"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    private static RequestPostProcessor token(UUID subject, String role) {
        return jwt().jwt(j -> j.subject(subject.toString()).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
