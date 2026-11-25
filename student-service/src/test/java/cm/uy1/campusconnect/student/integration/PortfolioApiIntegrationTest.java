package cm.uy1.campusconnect.student.integration;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "management.health.rabbit.enabled=false"
})
@AutoConfigureMockMvc
class PortfolioApiIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("student_db");

    static {
        POSTGRES.start();
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;

    @Test
    void studentWritesPresentationAndExperiencesVisibleToStaffAndPublic() throws Exception {
        UUID owner = UUID.randomUUID();
        String id = createStudent(owner);

        mvc.perform(put("/api/students/me/portfolio").with(student(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"headline":"Etudiante en M1","bio":"Passionnee d'architecture",
                                 "skills":["Java", "Docker", " Java ", "React"]}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headline").value("Etudiante en M1"))
                .andExpect(jsonPath("$.skills.length()").value(3));

        String created = mvc.perform(post("/api/students/me/experiences").with(student(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"INTERNSHIP","title":"Stage back-end","organization":"Orange",
                                 "startDate":"2026-06-01","endDate":"2026-08-31","link":"https://example.org"}"""))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String experienceId = json.readTree(created).get("id").asText();

        mvc.perform(put("/api/students/me/experiences/" + experienceId).with(student(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"INTERNSHIP","title":"Stage developpeuse back-end","organization":"",
                                 "startDate":"2026-06-01"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Stage developpeuse back-end"))
                .andExpect(jsonPath("$.organization").doesNotExist());

        mvc.perform(get("/api/students/" + id + "/portfolio").with(token(UUID.randomUUID(), "LECTURER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.experiences.length()").value(1));

        String token = json.readTree(mvc.perform(get("/api/students/" + id + "/qrcode/payload").with(student(owner)))
                .andReturn().getResponse().getContentAsString()).get("token").asText();
        mvc.perform(get("/api/students/public/portfolio/" + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("Passionnee d'architecture"));

        mvc.perform(get("/api/students/me/portfolio").with(student(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills[0]").value("Java"));

        mvc.perform(delete("/api/students/me/experiences/" + experienceId).with(student(owner)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/students/me/experiences/" + experienceId).with(student(owner)))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidOrForeignExperiencesAreRejected() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        createStudent(owner);
        String otherId = createStudent(other);

        mvc.perform(post("/api/students/me/experiences").with(student(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"PROJECT","title":"Projet","startDate":"2026-05-01","endDate":"2026-01-01",
                                 "link":"pas-un-lien"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.link").exists())
                .andExpect(jsonPath("$.errors.periodValid").exists());

        String created = mvc.perform(post("/api/students/me/experiences").with(student(other))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"PROJECT\",\"title\":\"Projet\",\"startDate\":\"2025-01-01\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String foreign = json.readTree(created).get("id").asText();

        mvc.perform(delete("/api/students/me/experiences/" + foreign).with(student(owner)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/students/" + otherId + "/portfolio").with(student(owner)))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/students/me/portfolio").with(token(UUID.randomUUID(), "LECTURER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/students/public/portfolio/" + UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    @Test
    void staffFindsStudentByMatricule() throws Exception {
        UUID owner = UUID.randomUUID();
        String id = createStudent(owner);
        String matricule = json.readTree(mvc.perform(get("/api/students/" + id).with(token(UUID.randomUUID(), "ADMIN")))
                .andReturn().getResponse().getContentAsString()).get("matricule").asText();

        mvc.perform(get("/api/students/matricule/" + matricule.toLowerCase()).with(token(UUID.randomUUID(), "LECTURER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
        mvc.perform(get("/api/students").param("q", matricule).with(token(UUID.randomUUID(), "LECTURER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    private String createStudent(UUID owner) throws Exception {
        String email = "portfolio." + owner.toString().substring(0, 8) + "@uy1.cm";
        String body = mvc.perform(post("/api/students").with(token(UUID.randomUUID(), "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"" + owner + "\",\"firstName\":\"Aline\",\"lastName\":\"Mbarga\","
                                + "\"email\":\"" + email + "\",\"level\":\"M1\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asText();
    }

    private static RequestPostProcessor student(UUID userId) {
        return token(userId, "STUDENT");
    }

    private static RequestPostProcessor token(UUID subject, String role) {
        return jwt().jwt(j -> j.subject(subject.toString()).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
