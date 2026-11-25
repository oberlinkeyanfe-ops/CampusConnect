package cm.uy1.campusconnect.student.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Profil demo : jeu de donnees charge par Flyway et jetons emis au format de l'Auth Service,
 * verifies par la vraie chaine de securite (aucun jeton simule dans ce test).
 */
@SpringBootTest(properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "management.health.rabbit.enabled=false"
})
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class DemoModeIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("student_db");

    static {
        POSTGRES.start();
    }

    private static final String ADMIN_ID = "00000000-0000-4000-8000-000000000001";
    private static final String LECTURER_ID = "00000000-0000-4000-8000-000000000002";
    private static final String FIRST_STUDENT_ID = "10000000-0000-4000-8000-000000000001";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;

    @Test
    void demoAccountsListStaffAndLinkedStudents() throws Exception {
        String body = mvc.perform(get("/api/demo/accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].role").value("ADMIN"))
                .andExpect(jsonPath("$[1].role").value("LECTURER"))
                .andReturn().getResponse().getContentAsString();

        JsonNode accounts = json.readTree(body);
        assertThat(accounts).hasSize(10);
        assertThat(accounts.get(2).get("role").asText()).isEqualTo("STUDENT");
    }

    @Test
    void studentTokenOpensOwnProfileAndMaturity() throws Exception {
        String token = token(FIRST_STUDENT_ID);

        mvc.perform(get("/api/students/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matricule").value("26CC00001"))
                .andExpect(jsonPath("$.lastName").value("Mbarga"));

        mvc.perform(get("/api/students/me/cmm").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courses.length()").value(6))
                .andExpect(jsonPath("$.courses[?(@.courseCode == 'INF4057')].level").value(4));

        mvc.perform(get("/api/students").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffTokensCarryTheirRole() throws Exception {
        mvc.perform(get("/api/students").header(HttpHeaders.AUTHORIZATION, "Bearer " + token(ADMIN_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(12));

        mvc.perform(get("/api/students/stats").header(HttpHeaders.AUTHORIZATION, "Bearer " + token(LECTURER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(12));
    }

    @Test
    void unknownAccountIsRejected() throws Exception {
        mvc.perform(post("/api/demo/token").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"99999999-0000-4000-8000-000000000000\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/demo/token").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void forgedTokenIsRejected() throws Exception {
        String token = token(ADMIN_ID);
        String forged = token.substring(0, token.length() - 4) + "abcd";
        mvc.perform(get("/api/students").header(HttpHeaders.AUTHORIZATION, "Bearer " + forged))
                .andExpect(status().isUnauthorized());
    }

    private String token(String userId) throws Exception {
        String body = mvc.perform(post("/api/demo/token").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"" + userId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("accessToken").asText();
    }
}
