package cm.uy1.campusconnect.course.contract;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import au.com.dius.pact.provider.spring.junit5.MockMvcTestTarget;
import au.com.dius.pact.provider.spring.junit5.PactVerificationSpringProvider;
import cm.uy1.campusconnect.course.domain.CourseStatus;
import cm.uy1.campusconnect.course.domain.Level;
import cm.uy1.campusconnect.course.domain.Semester;
import cm.uy1.campusconnect.course.exception.ApiException;
import cm.uy1.campusconnect.course.security.SecurityConfig;
import cm.uy1.campusconnect.course.service.CourseService;
import cm.uy1.campusconnect.course.service.PerformanceService;
import cm.uy1.campusconnect.course.web.CourseController;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.CourseResponse;

/**
 * Verification, cote fournisseur, du contrat ecrit par l'Enrollment Service : si une evolution
 * du Course Service casse ce que l'Enrollment Service attend (champ renomme, statut change...),
 * ce test echoue et bloque la livraison.
 */
@Provider("course-service")
@PactFolder("../enrollment-service/contracts/pacts")
@WebMvcTest(CourseController.class)
@Import(SecurityConfig.class)
class CourseServicePactVerificationTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private CourseService courseService;
    @MockBean
    private cm.uy1.campusconnect.course.timetable.TimetableService timetableService;
    @MockBean
    private PerformanceService performanceService;
    @MockBean
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void setUp(PactVerificationContext context) {
        // Le contrat ne fige pas le jeton : n'importe quel jeton bien forme represente un etudiant connecte
        when(jwtDecoder.decode(anyString())).thenAnswer(i -> Jwt.withTokenValue(i.getArgument(0))
                .header("alg", "HS256")
                .subject(UUID.randomUUID().toString())
                .claim("role", "STUDENT")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build());
        context.setTarget(new MockMvcTestTarget(mockMvc));
    }

    @TestTemplate
    @ExtendWith(PactVerificationSpringProvider.class)
    void verifyContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @State("le cours c0000000-0000-4000-8000-000000000001 existe et accepte des inscriptions")
    void existingCourse() {
        UUID id = UUID.fromString("c0000000-0000-4000-8000-000000000001");
        when(courseService.get(id)).thenReturn(new CourseResponse(id, "INF4057",
                "Architecture logicielle et microservices", null, 6, Semester.S1, Level.M1, "Informatique", 120,
                null, null, CourseStatus.ACTIVE, Instant.now(), Instant.now()));
    }

    @State("le cours c0000000-0000-4000-8000-0000000000ff n'existe pas")
    void unknownCourse() {
        when(courseService.get(UUID.fromString("c0000000-0000-4000-8000-0000000000ff")))
                .thenThrow(ApiException.courseNotFound());
    }
}
