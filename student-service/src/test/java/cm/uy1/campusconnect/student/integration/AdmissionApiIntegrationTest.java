package cm.uy1.campusconnect.student.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Year;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.PostgreSQLContainer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import cm.uy1.campusconnect.student.admission.AccountProvisioner;
import cm.uy1.campusconnect.student.admission.AccountProvisioner.AdmissionAccepted;
import cm.uy1.campusconnect.student.admission.AdmissionRepository;
import cm.uy1.campusconnect.student.admission.DossierCode;
import cm.uy1.campusconnect.student.repository.StudentRepository;

@SpringBootTest(properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "management.health.rabbit.enabled=false"
})
@AutoConfigureMockMvc
class AdmissionApiIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("student_db");

    static {
        POSTGRES.start();
    }

    private static final String BASE = "/api/students/admissions";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private AdmissionRepository admissions;
    @Autowired
    private StudentRepository students;
    @MockBean
    private AccountProvisioner accounts;

    private final UUID adminId = UUID.randomUUID();

    @BeforeEach
    void clean() {
        admissions.deleteAll();
        students.deleteAll();
        reset(accounts);
    }

    @Test
    void uneDemandeAccepteeOuvreUnDossierUnMatriculeEtUnCompte() throws Exception {
        String code = apply("Grace", "Abena", "grace.perso@exemple.cm");

        track(code, "grace.perso@exemple.cm")
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.matricule").doesNotExist());
        mvc.perform(get(BASE + "/pending-count").with(admin()))
                .andExpect(jsonPath("$.count").value(1));

        String id = firstId("PENDING");
        mvc.perform(post(BASE + "/" + id + "/accept").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.institutionalEmail").value("grace@campus-connect.com"))
                .andExpect(jsonPath("$.matricule").isNotEmpty());

        ArgumentCaptor<AdmissionAccepted> event = ArgumentCaptor.forClass(AdmissionAccepted.class);
        verify(accounts).provision(event.capture());
        assertThat(event.getValue().email()).isEqualTo("grace@campus-connect.com");
        assertThat(event.getValue().activationHash()).isEqualTo(DossierCode.hash(code));
        var student = students.findByUserId(event.getValue().userId()).orElseThrow();
        assertThat(student.getMatricule()).isEqualTo(event.getValue().matricule());
        assertThat(student.getProgram()).isEqualTo("Informatique");

        track(code.toLowerCase(), "GRACE.perso@exemple.cm")
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.matricule").value(student.getMatricule()))
                .andExpect(jsonPath("$.institutionalEmail").value("grace@campus-connect.com"));
        mvc.perform(get(BASE + "/pending-count").with(admin())).andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void unRefusEstMotiveEtVisibleDuCandidat() throws Exception {
        String code = apply("Paul", "Essono", "paul@exemple.cm");
        String id = firstId(null);

        mvc.perform(post(BASE + "/" + id + "/reject").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\" \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(BASE + "/" + id + "/reject").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Moyenne inférieure au seuil de la filière\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        track(code, "paul@exemple.cm")
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.reason").value("Moyenne inférieure au seuil de la filière"));
        mvc.perform(post(BASE + "/" + id + "/accept").with(admin()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ADMISSION_ALREADY_DECIDED"));
        assertThat(students.count()).isZero();

        // Après un refus, le candidat peut déposer une nouvelle demande.
        apply("Paul", "Essono", "paul@exemple.cm");
    }

    @Test
    void deuxAdmisDeMemePrenomRecoiventDesAdressesDifferentes() throws Exception {
        apply("Grace", "Abena", "g1@exemple.cm");
        apply("Grace", "Biloa", "g2@exemple.cm");
        for (JsonNode item : list("PENDING")) {
            mvc.perform(post(BASE + "/" + item.get("id").asText() + "/accept").with(admin()))
                    .andExpect(status().isOk());
        }
        assertThat(students.findAll()).extracting("email")
                .containsExactlyInAnyOrder("grace@campus-connect.com", "grace.abena@campus-connect.com");
    }

    @Test
    void siLeCompteNePeutPasEtreOuvertLAdmissionResteEnAttente() throws Exception {
        apply("Grace", "Abena", "grace.perso@exemple.cm");
        doThrow(new AmqpConnectException(new RuntimeException("broker"))).when(accounts).provision(any());

        mvc.perform(post(BASE + "/" + firstId("PENDING") + "/accept").with(admin()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("ACCOUNT_SERVICE_UNAVAILABLE"));

        assertThat(students.count()).isZero();
        assertThat(list("PENDING")).hasSize(1);
    }

    @Test
    void lesDemandesInvalidesOuEnDoubleSontRefusees() throws Exception {
        apply("Grace", "Abena", "grace.perso@exemple.cm");

        submit(application("Grace", "Abena", "GRACE.perso@exemple.cm"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ADMISSION_ALREADY_PENDING"));

        Map<String, Object> future = application("A", "B", "futur@exemple.cm");
        future.put("graduationYear", Year.now().getValue() + 1);
        submit(future).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_GRADUATION_YEAR"));

        Map<String, Object> invalid = application("A", "B", "pas-une-adresse");
        invalid.put("average", 21);
        submit(invalid).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.average").exists());
    }

    @Test
    void leSuiviExigeLeBonNumeroEtLaBonneAdresse() throws Exception {
        String code = apply("Grace", "Abena", "grace.perso@exemple.cm");

        track(code, "autre@exemple.cm").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ADMISSION_NOT_FOUND"));
        track("AAAA-BBBB-CCCC", "grace.perso@exemple.cm").andExpect(status().isNotFound());
    }

    @Test
    void seuleLaScolariteInstruitLesDemandes() throws Exception {
        apply("Grace", "Abena", "grace.perso@exemple.cm");
        String id = admissions.findAll().get(0).getId().toString();
        RequestPostProcessor student = jwt().jwt(j -> j.subject(UUID.randomUUID().toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_STUDENT"));

        mvc.perform(get(BASE)).andExpect(status().isUnauthorized());
        mvc.perform(get(BASE).with(student)).andExpect(status().isForbidden());
        mvc.perform(get(BASE + "/pending-count").with(student)).andExpect(status().isForbidden());
        mvc.perform(post(BASE + "/" + id + "/accept").with(student)).andExpect(status().isForbidden());
        mvc.perform(post(BASE + "/" + id + "/reject").with(student).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"x\"}")).andExpect(status().isForbidden());
        mvc.perform(post(BASE + "/" + UUID.randomUUID() + "/accept").with(admin()))
                .andExpect(status().isNotFound());
        mvc.perform(get(BASE).param("size", "500").param("page", "-1").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    private RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject(adminId.toString())).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private Map<String, Object> application(String firstName, String lastName, String email) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("firstName", firstName);
        body.put("lastName", lastName);
        body.put("email", email);
        body.put("phone", "+237 699 00 00 00");
        body.put("dateOfBirth", "2006-03-14");
        body.put("gender", "F");
        body.put("previousDiploma", "Baccalauréat C");
        body.put("previousInstitution", "Lycée Général Leclerc");
        body.put("graduationYear", 2024);
        body.put("average", 14.25);
        body.put("program", "Informatique");
        body.put("level", "L1");
        return body;
    }

    private org.springframework.test.web.servlet.ResultActions submit(Map<String, Object> body) throws Exception {
        return mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private String apply(String firstName, String lastName, String email) throws Exception {
        String response = submit(application(firstName, lastName, email))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("code").asText();
    }

    private org.springframework.test.web.servlet.ResultActions track(String code, String email) throws Exception {
        return mvc.perform(post(BASE + "/track").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("code", code, "email", email))));
    }

    private JsonNode list(String status) throws Exception {
        var request = get(BASE).with(admin());
        if (status != null) {
            request.param("status", status);
        }
        return json.readTree(mvc.perform(request).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("content");
    }

    private String firstId(String status) throws Exception {
        return list(status).get(0).get("id").asText();
    }
}
