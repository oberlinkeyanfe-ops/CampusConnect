package cm.uy1.inf4057.auth.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cm.uy1.inf4057.auth.account.AdmissionAcceptedListener.AdmissionAccepted;
import cm.uy1.inf4057.auth.user.AccountService;
import cm.uy1.inf4057.auth.user.Role;
import cm.uy1.inf4057.auth.user.User;
import cm.uy1.inf4057.auth.user.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest(properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "management.health.rabbit.enabled=false"
})
@AutoConfigureMockMvc
class AccountFlowIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("auth_db");

    static {
        POSTGRES.start();
    }

    private static final String CODE = "ABCD-EFGH-JKMN";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private AdmissionAcceptedListener listener;

    @BeforeEach
    void clean() {
        users.deleteAll();
    }

    @Test
    void unEtudiantAdmisActiveSonComptePuisSeConnecteParAdresseOuMatricule() throws Exception {
        UUID userId = UUID.randomUUID();
        AdmissionAccepted event = new AdmissionAccepted(userId, "grace@campus-connect.com", "Grace", "Abena",
                "26CC00042", AccountService.hash(CODE));
        listener.onAdmissionAccepted(event);
        listener.onAdmissionAccepted(event);
        assertThat(users.count()).isEqualTo(1);

        login("grace@campus-connect.com", "peu-importe").andExpect(status().isForbidden());

        activate("26cc00042", "ZZZZ-ZZZZ-ZZZZ", "MotDePasse!2026").andExpect(status().isUnauthorized());
        String token = token(activate("26cc00042", "abcd efgh jkmn", "MotDePasse!2026").andExpect(status().isOk()));

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.role").value("STUDENT"));

        login("grace@campus-connect.com", "MotDePasse!2026").andExpect(status().isOk());
        login("26CC00042", "MotDePasse!2026").andExpect(status().isOk());
        login("26CC00042", "mauvais").andExpect(status().isUnauthorized());
        // Le code ne sert qu'une fois.
        activate("26CC00042", CODE, "AutreMotDePasse!1").andExpect(status().isUnauthorized());
    }

    @Test
    void cinqMauvaisCodesBloquentLActivationJusquAUnNouveauCode() throws Exception {
        String admin = adminToken();
        JsonNode created = json.readTree(createStaff(admin, "Élise", "Nkoulou", "LECTURER")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.account.email").value("elise.nkoulou@personnel.campus-connect.com"))
                .andExpect(jsonPath("$.account.activated").value(false))
                .andReturn().getResponse().getContentAsString());
        String email = created.get("account").get("email").asText();
        String id = created.get("account").get("id").asText();

        for (int i = 0; i < User.MAX_ACTIVATION_ATTEMPTS; i++) {
            activate(email, "AAAA-AAAA-AAAA", "MotDePasse!2026").andExpect(status().isUnauthorized());
        }
        activate(email, created.get("activationCode").asText(), "MotDePasse!2026").andExpect(status().isLocked());

        String fresh = json.readTree(mvc.perform(post("/api/auth/accounts/" + id + "/activation-code")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .get("activationCode").asText();
        String token = token(activate(email, fresh, "MotDePasse!2026").andExpect(status().isOk()));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.role").value("LECTURER"));
    }

    @Test
    void laScolariteGereLesComptesDuPersonnel() throws Exception {
        String admin = adminToken();
        String first = json.readTree(createStaff(admin, "Jean", "Mbarga", "LECTURER").andReturn()
                .getResponse().getContentAsString()).get("account").get("id").asText();
        createStaff(admin, "Jean", "Mbarga", "ADMIN")
                .andExpect(jsonPath("$.account.email").value("jean.mbarga2@personnel.campus-connect.com"));
        createStaff(admin, "Jean", "Mbarga", "STUDENT").andExpect(status().isBadRequest());
        createStaff(admin, " ", "Mbarga", "LECTURER").andExpect(status().isBadRequest());

        mvc.perform(get("/api/auth/accounts").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        mvc.perform(put("/api/auth/accounts/" + first + "/enabled").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
        String self = users.findByEmail("scolarite@campus-connect.com").orElseThrow().getId().toString();
        mvc.perform(put("/api/auth/accounts/" + self + "/enabled").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/auth/accounts/" + UUID.randomUUID() + "/enabled")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":true}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/auth/accounts/" + UUID.randomUUID() + "/activation-code")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isNotFound());
    }

    @Test
    void lesComptesSontReservesALaScolariteEtLInscriptionLibreEstFermee() throws Exception {
        listener.onAdmissionAccepted(new AdmissionAccepted(UUID.randomUUID(), "paul@campus-connect.com", "Paul",
                "Essono", "26CC00043", AccountService.hash(CODE)));
        String student = token(activate("paul@campus-connect.com", CODE, "MotDePasse!2026"));

        mvc.perform(get("/api/auth/accounts")).andExpect(status().isForbidden());
        mvc.perform(get("/api/auth/accounts").header("Authorization", "Bearer " + student))
                .andExpect(status().isForbidden());
        createStaff(student, "A", "B", "ADMIN").andExpect(status().isForbidden());

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", "libre@exemple.cm",
                                "password", "MotDePasse!2026", "firstName", "A", "lastName", "B"))))
                .andExpect(status().isForbidden());
        assertThat(users.findByEmail("libre@exemple.cm")).isEmpty();
    }

    @Test
    void lePremierAdministrateurEstCreeAuDemarrageUneSeuleFois() {
        new AdminBootstrap(users, passwordEncoder, "", "").run(new DefaultApplicationArguments());
        new AdminBootstrap(users, passwordEncoder, "chef@campus-connect.com", "court").run(new DefaultApplicationArguments());
        assertThat(users.count()).isZero();

        new AdminBootstrap(users, passwordEncoder, " Chef@Campus-Connect.com ", "UnMotDePasseLong!1")
                .run(new DefaultApplicationArguments());
        new AdminBootstrap(users, passwordEncoder, "autre@campus-connect.com", "UnMotDePasseLong!1")
                .run(new DefaultApplicationArguments());

        assertThat(users.findAll()).singleElement()
                .satisfies(u -> {
                    assertThat(u.getEmail()).isEqualTo("chef@campus-connect.com");
                    assertThat(u.getRole()).isEqualTo(Role.ADMIN);
                });
    }

    private String adminToken() throws Exception {
        users.save(new User("scolarite@campus-connect.com", passwordEncoder.encode("UnMotDePasseLong!1"),
                "Service", "Scolarité", Role.ADMIN));
        return token(login("scolarite@campus-connect.com", "UnMotDePasseLong!1").andExpect(status().isOk()));
    }

    private ResultActions login(String identifier, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", identifier, "password", password))));
    }

    private ResultActions activate(String identifier, String code, String password) throws Exception {
        return mvc.perform(post("/api/auth/activate").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("identifier", identifier, "code", code, "password", password))));
    }

    private ResultActions createStaff(String token, String firstName, String lastName, String role) throws Exception {
        return mvc.perform(post("/api/auth/accounts").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("firstName", firstName, "lastName", lastName, "role", role))));
    }

    private String token(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString()).get("accessToken").asText();
    }
}
