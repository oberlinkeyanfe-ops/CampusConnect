package cm.uy1.campusconnect.course.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.fasterxml.jackson.databind.ObjectMapper;

import cm.uy1.campusconnect.course.messaging.EnrollmentEventMessage;
import cm.uy1.campusconnect.course.repository.GradeRepository;
import cm.uy1.campusconnect.course.repository.RosterRepository;

/**
 * Service + vraie base PostgreSQL + vrai RabbitMQ (Testcontainers). Ignore automatiquement
 * si Docker n'est pas disponible sur le poste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class CourseApiIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("course_db");

    @Container
    @ServiceConnection
    static final RabbitMQContainer RABBIT = new RabbitMQContainer("rabbitmq:3.13-management-alpine");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private RosterRepository roster;
    @Autowired
    private GradeRepository grades;

    @Test
    void courseLifecycleWithEnrollmentEventsAndGrades() throws Exception {
        UUID lecturerId = UUID.randomUUID();
        String code = "IT-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        String created = mvc.perform(post("/api/courses").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s","title":"Tests et qualite","credits":5,"semester":"S2",
                                 "level":"M1","program":"Informatique","capacity":30}""".formatted(code.toLowerCase())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(code))
                .andReturn().getResponse().getContentAsString();
        UUID courseId = UUID.fromString(json.readTree(created).get("id").asText());

        // Code deja utilise
        mvc.perform(post("/api/courses").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s","title":"Doublon","credits":5,"semester":"S2","level":"M1","capacity":30}"""
                                .formatted(code)))
                .andExpect(status().isConflict());

        mvc.perform(put("/api/courses/" + courseId + "/lecturer").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lecturerId\":\"" + lecturerId + "\",\"lecturerName\":\"Dr. Abena\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lecturerName").value("Dr. Abena"));

        mvc.perform(get("/api/courses").param("q", code.toLowerCase()).with(student(UUID.randomUUID())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/courses/mine").with(lecturer(lecturerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(courseId.toString()));

        // Inscription publiee par l'Enrollment Service -> liste des inscrits
        UUID studentId = UUID.randomUUID();
        UUID enrollmentId = UUID.randomUUID();
        EnrollmentEventMessage event = new EnrollmentEventMessage(enrollmentId, studentId, "26CC00042",
                "Aline Mbarga", "aline@uy1.cm", courseId, code, "Tests et qualite", Instant.now());
        rabbitTemplate.convertAndSend("campus.events", "enrollment.created", event);
        await().atMost(Duration.ofSeconds(15)).until(() ->
                roster.existsByCourseIdAndStudentIdAndActiveTrue(courseId, studentId));

        // Un etudiant non inscrit ne peut pas etre note
        mvc.perform(put("/api/courses/" + courseId + "/grades/" + UUID.randomUUID()).with(lecturer(lecturerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"continuousAssessment\":12,\"practicalWork\":12,\"exam\":12}"))
                .andExpect(status().isUnprocessableEntity());

        // Un autre enseignant non plus
        mvc.perform(put("/api/courses/" + courseId + "/grades/" + studentId).with(lecturer(UUID.randomUUID()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"continuousAssessment\":12,\"practicalWork\":12,\"exam\":12}"))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/courses/" + courseId + "/grades/" + studentId).with(lecturer(lecturerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"continuousAssessment\":15,\"practicalWork\":17.5,\"exam\":13,\"comment\":\"Serieux\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.finalMark").value(14.5))
                .andExpect(jsonPath("$.mention").value("Bien"));
        assertThat(grades.findByCourseIdAndStudentId(courseId, studentId)).isPresent();

        mvc.perform(get("/api/courses/" + courseId + "/performance").with(lecturer(lecturerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrolled").value(1))
                .andExpect(jsonPath("$.graded").value(1))
                .andExpect(jsonPath("$.average").value(14.5))
                .andExpect(jsonPath("$.distribution.B").value(1))
                .andExpect(jsonPath("$.students[0].matricule").value("26CC00042"))
                .andExpect(jsonPath("$.students[0].rank").value(1));

        mvc.perform(get("/api/courses/me/grades").with(student(studentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creditsEarned").value(5))
                .andExpect(jsonPath("$.courses[0].courseCode").value(code));

        // Suppression refusee tant qu'un etudiant est inscrit
        mvc.perform(delete("/api/courses/" + courseId).with(admin())).andExpect(status().isConflict());

        rabbitTemplate.convertAndSend("campus.events", "enrollment.cancelled", event);
        await().atMost(Duration.ofSeconds(15)).until(() ->
                !roster.existsByCourseIdAndStudentIdAndActiveTrue(courseId, studentId));

        mvc.perform(delete("/api/courses/" + courseId).with(admin())).andExpect(status().isNoContent());
        mvc.perform(get("/api/courses/" + courseId).with(admin())).andExpect(status().isNotFound());
    }

    private static RequestPostProcessor admin() {
        return token(UUID.randomUUID(), "ADMIN");
    }

    private static RequestPostProcessor lecturer(UUID id) {
        return token(id, "LECTURER");
    }

    private static RequestPostProcessor student(UUID id) {
        return token(id, "STUDENT");
    }

    private static RequestPostProcessor token(UUID subject, String role) {
        return jwt().jwt(j -> j.subject(subject.toString()).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
