package cm.uy1.campusconnect.student.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.PostgreSQLContainer;

import com.fasterxml.jackson.databind.ObjectMapper;

import cm.uy1.campusconnect.student.photo.PhotoFixtures;

@SpringBootTest(properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "management.health.rabbit.enabled=false"
})
@AutoConfigureMockMvc
class StudentPhotoApiIntegrationTest {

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
    void lEtudiantDeposeSaPhotoPuisLaRetire() throws Exception {
        UUID owner = UUID.randomUUID();
        createStudent(owner);

        mvc.perform(get("/api/students/me").with(student(owner)))
                .andExpect(jsonPath("$.photoUpdatedAt").doesNotExist());
        mvc.perform(get("/api/students/me/photo").with(student(owner)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PHOTO_NOT_FOUND"));

        mvc.perform(upload("/api/students/me/photo", PhotoFixtures.jpeg(700, 900)).with(student(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUpdatedAt").exists());

        mvc.perform(get("/api/students/me").with(student(owner)))
                .andExpect(jsonPath("$.photoUpdatedAt").exists());

        byte[] stored = mvc.perform(get("/api/students/me/photo").with(student(owner)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("private")))
                .andReturn().getResponse().getContentAsByteArray();
        var image = ImageIO.read(new ByteArrayInputStream(stored));
        assertThat(image.getWidth()).isEqualTo(413);
        assertThat(image.getHeight()).isEqualTo(531);

        // Un second dépôt remplace le premier : une seule photo par dossier.
        mvc.perform(upload("/api/students/me/photo", PhotoFixtures.png(350, 450)).with(student(owner)))
                .andExpect(status().isOk());

        mvc.perform(delete("/api/students/me/photo").with(student(owner)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/students/me/photo").with(student(owner)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/students/me").with(student(owner)))
                .andExpect(jsonPath("$.photoUpdatedAt").doesNotExist());
        // Retirer une photo absente n'est pas une erreur.
        mvc.perform(delete("/api/students/me/photo").with(student(owner)))
                .andExpect(status().isNoContent());
    }

    @Test
    void unFichierNonConformeEstRefuseSansRienEnregistrer() throws Exception {
        UUID owner = UUID.randomUUID();
        createStudent(owner);

        mvc.perform(upload("/api/students/me/photo", PhotoFixtures.jpeg(900, 700)).with(student(owner)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PHOTO_BAD_RATIO"));
        mvc.perform(upload("/api/students/me/photo", "pas une image".getBytes()).with(student(owner)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PHOTO_UNSUPPORTED"));
        mvc.perform(upload("/api/students/me/photo", new byte[0]).with(student(owner)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PHOTO_EMPTY"));
        // Requête multipart sans la partie « file »
        mvc.perform(multipart(HttpMethod.PUT, "/api/students/me/photo")
                        .file(new MockMultipartFile("autre", "x.jpg", "image/jpeg", PhotoFixtures.jpeg(700, 900)))
                        .with(student(owner)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PHOTO_EMPTY"));

        mvc.perform(get("/api/students/me/photo").with(student(owner)))
                .andExpect(status().isNotFound());
    }

    @Test
    void seulsLeProprietaireEtLePersonnelVoientLaPhoto() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();
        String id = createStudent(owner);
        createStudent(stranger);

        mvc.perform(upload("/api/students/me/photo", PhotoFixtures.jpeg(700, 900)).with(student(owner)))
                .andExpect(status().isOk());

        mvc.perform(get("/api/students/" + id + "/photo").with(student(owner))).andExpect(status().isOk());
        mvc.perform(get("/api/students/" + id + "/photo").with(token(UUID.randomUUID(), "LECTURER")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/students/" + id + "/photo").with(token(UUID.randomUUID(), "ADMIN")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/students/" + id + "/photo").with(student(stranger)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/students/" + id + "/photo")).andExpect(status().isUnauthorized());

        // Un enseignant consulte, il ne dépose pas ; un étudiant ne passe pas par la route d'administration.
        mvc.perform(upload("/api/students/" + id + "/photo", PhotoFixtures.jpeg(700, 900))
                        .with(token(UUID.randomUUID(), "LECTURER")))
                .andExpect(status().isForbidden());
        mvc.perform(upload("/api/students/" + id + "/photo", PhotoFixtures.jpeg(700, 900)).with(student(owner)))
                .andExpect(status().isForbidden());
        mvc.perform(upload("/api/students/me/photo", PhotoFixtures.jpeg(700, 900))
                        .with(token(UUID.randomUUID(), "ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void laScolariteGereLaPhotoDUnDossierEtLeProfilPublicLExpose() throws Exception {
        UUID owner = UUID.randomUUID();
        String id = createStudent(owner);
        RequestPostProcessor admin = token(UUID.randomUUID(), "ADMIN");

        mvc.perform(upload("/api/students/" + id + "/photo", PhotoFixtures.jpeg(700, 900)).with(admin))
                .andExpect(status().isOk());
        mvc.perform(get("/api/students/" + id).with(admin))
                .andExpect(jsonPath("$.photoUpdatedAt").exists());

        String payload = mvc.perform(get("/api/students/" + id + "/qrcode/payload").with(student(owner)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String publicToken = json.readTree(payload).get("token").asText();

        mvc.perform(get("/api/students/public/photo/" + publicToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("public")));
        mvc.perform(get("/api/students/public/photo/" + UUID.randomUUID()))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/students/" + id + "/photo").with(admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/students/public/photo/" + publicToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PHOTO_NOT_FOUND"));
        mvc.perform(delete("/api/students/" + id + "/photo").with(student(owner)))
                .andExpect(status().isForbidden());
        mvc.perform(upload("/api/students/" + UUID.randomUUID() + "/photo", PhotoFixtures.jpeg(700, 900)).with(admin))
                .andExpect(status().isNotFound());
    }

    private static MockMultipartHttpServletRequestBuilder upload(String path, byte[] bytes) {
        return multipart(HttpMethod.PUT, path)
                .file(new MockMultipartFile("file", "photo.jpg", "image/jpeg", bytes));
    }

    private String createStudent(UUID owner) throws Exception {
        String email = "photo." + owner.toString().substring(0, 8) + "@uy1.cm";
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
