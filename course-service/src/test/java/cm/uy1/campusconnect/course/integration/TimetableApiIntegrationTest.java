package cm.uy1.campusconnect.course.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.fasterxml.jackson.databind.ObjectMapper;

/** Emploi du temps contre une vraie base PostgreSQL : règles de conflit, filtres et droits. */
@SpringBootTest(properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "management.health.rabbit.enabled=false"
})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class TimetableApiIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("course_db");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;

    @Test
    void laScolariteGereLesSalles() throws Exception {
        String code = unique("SALLE");
        String id = createRoom(code, 60, "CLASSROOM");

        mvc.perform(post("/api/courses/rooms").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(room(code, 60, "CLASSROOM")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROOM_CODE_ALREADY_USED"));
        mvc.perform(post("/api/courses/rooms").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"x\",\"name\":\"\",\"capacity\":0}"))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/courses/rooms/" + id).with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Salle rénovée\",\"building\":\" \",\"capacity\":90,\"type\":\"LAB\",\"active\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Salle rénovée"))
                .andExpect(jsonPath("$.capacity").value(90))
                .andExpect(jsonPath("$.building").doesNotExist());

        mvc.perform(get("/api/courses/rooms").with(student()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code=='" + code + "')].type").value("LAB"));

        mvc.perform(post("/api/courses/rooms").with(lecturer(UUID.randomUUID())).contentType(MediaType.APPLICATION_JSON)
                        .content(room(unique("X"), 10, "LAB")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/courses/rooms/" + id).with(student())).andExpect(status().isForbidden());
        mvc.perform(get("/api/courses/rooms")).andExpect(status().isUnauthorized());

        mvc.perform(delete("/api/courses/rooms/" + id).with(admin())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/courses/rooms/" + id).with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROOM_NOT_FOUND"));
        mvc.perform(put("/api/courses/rooms/" + id).with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Fantôme\",\"capacity\":10,\"type\":\"LAB\",\"active\":true}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void uneSeanceEstPlanifieePuisDeplaceePuisAnnulee() throws Exception {
        UUID lecturer = UUID.randomUUID();
        String program = unique("Filiere");
        String course = createCourse(program, "M1", "S1", 50, lecturer);
        String roomId = createRoom(unique("R"), 60, "CLASSROOM");

        String created = schedule(course, roomId, "MONDAY", "08:00", "10:00", "CM")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dayOfWeek").value("MONDAY"))
                .andExpect(jsonPath("$.startTime").value("08:00"))
                .andExpect(jsonPath("$.endTime").value("10:00"))
                .andExpect(jsonPath("$.lecturerName").value("Dr Test"))
                .andExpect(jsonPath("$.program").value(program))
                .andReturn().getResponse().getContentAsString();
        String sessionId = json.readTree(created).get("id").asText();

        // Deux séances qui se suivent ne se chevauchent pas.
        schedule(course, roomId, "MONDAY", "10:00", "12:00", "TD").andExpect(status().isCreated());

        // Déplacer une séance sur elle-même n'est pas un conflit avec elle-même.
        mvc.perform(put("/api/courses/sessions/" + sessionId).with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(session(roomId, "MONDAY", "08:30", "10:00", "CM")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startTime").value("08:30"));
        // … mais la déplacer sur la séance voisine en est un.
        mvc.perform(put("/api/courses/sessions/" + sessionId).with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(session(roomId, "MONDAY", "09:00", "11:00", "CM")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROOM_CONFLICT"));

        mvc.perform(get("/api/courses/" + course + "/sessions").with(student()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].startTime").value("08:30"))
                .andExpect(jsonPath("$[1].type").value("TD"));
        mvc.perform(get("/api/courses/timetable/mine").with(lecturer(lecturer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/courses/timetable/mine").with(student())).andExpect(status().isForbidden());

        // Une salle occupée ne se supprime pas.
        mvc.perform(delete("/api/courses/rooms/" + roomId).with(admin()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROOM_IN_USE"));

        mvc.perform(delete("/api/courses/sessions/" + sessionId).with(lecturer(lecturer)))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/courses/sessions/" + sessionId).with(admin())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/courses/sessions/" + sessionId).with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SESSION_NOT_FOUND"));
        mvc.perform(get("/api/courses/" + UUID.randomUUID() + "/sessions").with(student()))
                .andExpect(status().isNotFound());
    }

    @Test
    void lesConflitsDeSalleDEnseignantEtDePromotionSontRefuses() throws Exception {
        UUID lecturer = UUID.randomUUID();
        String program = unique("Filiere");
        String first = createCourse(program, "M1", "S1", 40, lecturer);
        String sameLecturer = createCourse(unique("Autre"), "L3", "S1", 40, lecturer);
        String sameCohort = createCourse(program, "M1", "S1", 40, UUID.randomUUID());
        String otherSemester = createCourse(program, "M1", "S2", 40, lecturer);
        String roomA = createRoom(unique("A"), 100, "AMPHI");
        String roomB = createRoom(unique("B"), 100, "AMPHI");

        schedule(first, roomA, "TUESDAY", "10:00", "12:00", "CM").andExpect(status().isCreated());

        // Même salle, créneau qui chevauche, par un cours sans lien : la salle est prise.
        String stranger = createCourse(unique("Loin"), "L1", "S1", 40, UUID.randomUUID());
        schedule(stranger, roomA, "TUESDAY", "11:00", "13:00", "CM")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROOM_CONFLICT"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("mardi")));

        // Autre salle, mais le même enseignant.
        schedule(sameLecturer, roomB, "TUESDAY", "09:00", "10:30", "CM")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LECTURER_CONFLICT"));

        // Autre salle, autre enseignant, mais la même promotion.
        schedule(sameCohort, roomB, "TUESDAY", "11:30", "12:30", "TD")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COHORT_CONFLICT"));

        // Un autre jour, ou un autre semestre, tout redevient possible.
        schedule(sameLecturer, roomB, "WEDNESDAY", "09:00", "10:30", "CM").andExpect(status().isCreated());
        schedule(otherSemester, roomA, "TUESDAY", "10:00", "12:00", "CM").andExpect(status().isCreated());

        // Filtres de consultation
        mvc.perform(get("/api/courses/timetable").param("program", program).param("level", "M1")
                        .param("semester", "S1").with(student()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].courseId").value(first));
        mvc.perform(get("/api/courses/timetable").param("lecturerId", lecturer.toString()).with(student()))
                .andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/api/courses/timetable").param("roomId", roomA).param("semester", "S2").with(student()))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].courseId").value(otherSemester));
        mvc.perform(get("/api/courses/timetable").param("courseIds", first + "," + sameLecturer).with(student()))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].dayOfWeek").value("TUESDAY"))
                .andExpect(jsonPath("$[1].dayOfWeek").value("WEDNESDAY"));
        mvc.perform(get("/api/courses/timetable").param("courseIds", "").with(student()))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void lesCreneauxEtLesSallesInadaptesSontRefuses() throws Exception {
        String course = createCourse(unique("Filiere"), "L2", "S1", 80, UUID.randomUUID());
        String small = createRoom(unique("P"), 30, "CLASSROOM");
        String fine = createRoom(unique("G"), 200, "AMPHI");

        schedule(course, small, "MONDAY", "08:00", "10:00", "CM")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ROOM_TOO_SMALL"));
        schedule(course, fine, "SUNDAY", "08:00", "10:00", "CM")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
        schedule(course, fine, "MONDAY", "10:00", "08:00", "CM")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
        schedule(course, fine, "MONDAY", "06:00", "08:00", "CM")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
        schedule(course, fine, "MONDAY", "19:00", "21:00", "CM")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
        schedule(course, fine, "MONDAY", "08:00", "08:15", "CM")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
        schedule(course, UUID.randomUUID().toString(), "MONDAY", "08:00", "10:00", "CM")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ROOM_NOT_FOUND"));
        schedule(UUID.randomUUID().toString(), fine, "MONDAY", "08:00", "10:00", "CM")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"));
        mvc.perform(post("/api/courses/" + course + "/sessions").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":\"" + fine + "\"}"))
                .andExpect(status().isBadRequest());
        schedule(course, fine, "MONDAY", "08:00", "10:00", "CM", lecturer(UUID.randomUUID()))
                .andExpect(status().isForbidden());

        // Salle désactivée
        mvc.perform(put("/api/courses/rooms/" + fine).with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Fermée\",\"capacity\":200,\"type\":\"AMPHI\",\"active\":false}"))
                .andExpect(status().isOk());
        schedule(course, fine, "MONDAY", "08:00", "10:00", "CM")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("ROOM_INACTIVE"));

        // Cours archivé
        String archived = createCourse(unique("Filiere"), "L2", "S1", 20, null);
        mvc.perform(put("/api/courses/" + archived).with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Ancien cours\",\"credits\":3,\"semester\":\"S1\",\"level\":\"L2\","
                                + "\"capacity\":20,\"status\":\"ARCHIVED\"}"))
                .andExpect(status().isOk());
        schedule(archived, small, "MONDAY", "08:00", "10:00", "CM")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("COURSE_ARCHIVED"));
    }

    @Test
    void unEnseignantOccupeNePeutPasReprendreUnCoursDejaPlanifie() throws Exception {
        UUID busy = UUID.randomUUID();
        String his = createCourse(unique("Filiere"), "M1", "S1", 30, busy);
        String orphan = createCourse(unique("Filiere"), "L3", "S1", 30, null);
        String roomA = createRoom(unique("A"), 50, "CLASSROOM");
        String roomB = createRoom(unique("B"), 50, "CLASSROOM");

        schedule(his, roomA, "THURSDAY", "14:00", "16:00", "CM").andExpect(status().isCreated());
        // Un cours sans enseignant se planifie : seul le conflit d'enseignant est ignoré.
        schedule(orphan, roomB, "THURSDAY", "15:00", "17:00", "CM")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lecturerId").doesNotExist());

        mvc.perform(put("/api/courses/" + orphan + "/lecturer").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lecturerId\":\"" + busy + "\",\"lecturerName\":\"Dr Test\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LECTURER_CONFLICT"));

        UUID free = UUID.randomUUID();
        mvc.perform(put("/api/courses/" + orphan + "/lecturer").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lecturerId\":\"" + free + "\",\"lecturerName\":\"Dr Libre\"}"))
                .andExpect(status().isOk());
        // Réaffecter le même enseignant à son propre cours ne le met pas en conflit avec lui-même.
        mvc.perform(put("/api/courses/" + his + "/lecturer").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lecturerId\":\"" + busy + "\",\"lecturerName\":\"Dr Test\"}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/courses/" + UUID.randomUUID() + "/lecturer").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lecturerId\":\"" + free + "\",\"lecturerName\":\"Dr Libre\"}"))
                .andExpect(status().isNotFound());
    }

    /** Vingt planifications simultanées de la même salle au même créneau : une seule doit aboutir. */
    @Test
    void uneSalleNEstJamaisReserveeDeuxFoisEnConcurrence() throws Exception {
        String roomId = createRoom(unique("C"), 500, "AMPHI");
        int contenders = 20;
        List<String> courses = new ArrayList<>();
        for (int i = 0; i < contenders; i++) {
            courses.add(createCourse(unique("Filiere"), "L1", "S1", 30, UUID.randomUUID()));
        }

        ExecutorService pool = Executors.newFixedThreadPool(contenders);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (String course : courses) {
            results.add(pool.submit(() -> {
                start.await();
                return schedule(course, roomId, "SATURDAY", "08:00", "10:00", "CM")
                        .andReturn().getResponse().getStatus();
            }));
        }
        start.countDown();

        int created = 0;
        int refused = 0;
        for (Future<Integer> result : results) {
            int status = result.get();
            if (status == 201) {
                created++;
            } else if (status == 409) {
                refused++;
            }
        }
        pool.shutdown();

        assertThat(created).isEqualTo(1);
        assertThat(refused).isEqualTo(contenders - 1);
        mvc.perform(get("/api/courses/timetable").param("roomId", roomId).with(student()))
                .andExpect(jsonPath("$.length()").value(1));
    }

    // ------------------------------------------------------------------ outils

    private ResultActions schedule(String course, String roomId, String day, String start, String end, String type)
            throws Exception {
        return schedule(course, roomId, day, start, end, type, admin());
    }

    private ResultActions schedule(String course, String roomId, String day, String start, String end, String type,
                                   RequestPostProcessor as) throws Exception {
        return mvc.perform(post("/api/courses/" + course + "/sessions").with(as)
                .contentType(MediaType.APPLICATION_JSON).content(session(roomId, day, start, end, type)));
    }

    private static String session(String roomId, String day, String start, String end, String type) {
        return "{\"roomId\":\"%s\",\"dayOfWeek\":\"%s\",\"startTime\":\"%s\",\"endTime\":\"%s\",\"type\":\"%s\"}"
                .formatted(roomId, day, start, end, type);
    }

    private static String room(String code, int capacity, String type) {
        return "{\"code\":\"%s\",\"name\":\"Salle %s\",\"building\":\"Bloc A\",\"capacity\":%d,\"type\":\"%s\"}"
                .formatted(code, code, capacity, type);
    }

    private String createRoom(String code, int capacity, String type) throws Exception {
        String body = mvc.perform(post("/api/courses/rooms").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(room(code, capacity, type)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asText();
    }

    private String createCourse(String program, String level, String semester, int capacity, UUID lecturer)
            throws Exception {
        String lecturerJson = lecturer == null ? ""
                : ",\"lecturerId\":\"" + lecturer + "\",\"lecturerName\":\"Dr Test\"";
        String body = mvc.perform(post("/api/courses").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"%s\",\"title\":\"Cours de test\",\"credits\":4,\"semester\":\"%s\","
                                .formatted(unique("C"), semester)
                                + "\"level\":\"%s\",\"program\":\"%s\",\"capacity\":%d%s}"
                                .formatted(level, program, capacity, lecturerJson)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asText();
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private static RequestPostProcessor admin() {
        return token(UUID.randomUUID(), "ADMIN");
    }

    private static RequestPostProcessor lecturer(UUID id) {
        return token(id, "LECTURER");
    }

    private static RequestPostProcessor student() {
        return token(UUID.randomUUID(), "STUDENT");
    }

    private static RequestPostProcessor token(UUID subject, String role) {
        return jwt().jwt(j -> j.subject(subject.toString()).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
