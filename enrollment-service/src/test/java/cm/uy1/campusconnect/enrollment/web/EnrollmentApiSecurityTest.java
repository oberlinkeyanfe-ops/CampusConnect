package cm.uy1.campusconnect.enrollment.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import cm.uy1.campusconnect.enrollment.domain.EnrollmentStatus;
import cm.uy1.campusconnect.enrollment.exception.ApiException;
import cm.uy1.campusconnect.enrollment.security.CurrentUser;
import cm.uy1.campusconnect.enrollment.security.SecurityConfig;
import cm.uy1.campusconnect.enrollment.service.EnrollmentService;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.AvailabilityResponse;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.EnrollmentResponse;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.PageResponse;

@WebMvcTest(EnrollmentController.class)
@Import(SecurityConfig.class)
class EnrollmentApiSecurityTest {

    @Autowired
    private MockMvc mvc;
    @MockBean
    private EnrollmentService enrollmentService;

    static EnrollmentResponse response(UUID id, UUID studentId, EnrollmentStatus status) {
        return new EnrollmentResponse(id, studentId, "26CC00004", "Daniel Tchoupo", UUID.randomUUID(), "INF4057",
                "Architecture", status, Instant.now(), null);
    }

    @Test
    void studentEnrollsAndTokenIsRelayed() throws Exception {
        UUID me = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        when(enrollmentService.enroll(any(), any(CurrentUser.class), eq("jeton-etudiant")))
                .thenReturn(response(id, me, EnrollmentStatus.ACTIVE));

        mvc.perform(post("/api/enrollments").with(token(me, "STUDENT", "jeton-etudiant"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"courseId\":\"" + courseId + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/api/enrollments/" + id)))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void lecturerAndAnonymousCannotEnroll() throws Exception {
        String body = "{\"courseId\":\"" + UUID.randomUUID() + "\"}";
        mvc.perform(post("/api/enrollments").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/enrollments").with(token(UUID.randomUUID(), "LECTURER", "t"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        verifyNoInteractions(enrollmentService);
    }

    @Test
    void courseIsRequiredAndBusinessErrorsAreProblemDetails() throws Exception {
        mvc.perform(post("/api/enrollments").with(token(UUID.randomUUID(), "STUDENT", "t"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.courseId").exists());

        when(enrollmentService.enroll(any(), any(CurrentUser.class), any()))
                .thenThrow(ApiException.courseFull("GL-DEVOPS"));
        mvc.perform(post("/api/enrollments").with(token(UUID.randomUUID(), "STUDENT", "t"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"courseId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COURSE_FULL"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("GL-DEVOPS")));
    }

    @Test
    void malformedBodyAndConcurrentUpdatesAreReported() throws Exception {
        UUID id = UUID.randomUUID();
        when(enrollmentService.cancel(eq(id), any(CurrentUser.class)))
                .thenThrow(new org.springframework.orm.ObjectOptimisticLockingFailureException("Enrollment", id));

        mvc.perform(post("/api/enrollments").with(token(UUID.randomUUID(), "STUDENT", "t"))
                        .contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        mvc.perform(post("/api/enrollments/" + id + "/cancel").with(token(UUID.randomUUID(), "ADMIN", "t")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_UPDATE"));
    }

    @Test
    void studentListsOwnEnrollmentsOnly() throws Exception {
        UUID me = UUID.randomUUID();
        when(enrollmentService.forStudent(me, EnrollmentStatus.ACTIVE))
                .thenReturn(List.of(response(UUID.randomUUID(), me, EnrollmentStatus.ACTIVE)));

        mvc.perform(get("/api/enrollments/me").param("status", "ACTIVE").with(token(me, "STUDENT", "t")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].studentId").value(me.toString()));
        mvc.perform(get("/api/enrollments").with(token(me, "STUDENT", "t"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/enrollments/me").with(token(me, "ADMIN", "t"))).andExpect(status().isForbidden());
    }

    @Test
    void staffSearchesEnrollmentsOfACourse() throws Exception {
        UUID courseId = UUID.randomUUID();
        when(enrollmentService.search(eq(courseId), any(), any(), any()))
                .thenReturn(new PageResponse<>(List.of(response(UUID.randomUUID(), UUID.randomUUID(),
                        EnrollmentStatus.ACTIVE)), 0, 50, 1, 1));

        mvc.perform(get("/api/enrollments").param("courseId", courseId.toString()).param("size", "1000")
                        .with(token(UUID.randomUUID(), "LECTURER", "t")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void getCancelAndAvailability() throws Exception {
        UUID me = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        when(enrollmentService.get(eq(id), any(CurrentUser.class))).thenReturn(response(id, me, EnrollmentStatus.ACTIVE));
        when(enrollmentService.cancel(eq(id), any(CurrentUser.class)))
                .thenReturn(response(id, me, EnrollmentStatus.CANCELLED));
        when(enrollmentService.availability(courseId, "t"))
                .thenReturn(new AvailabilityResponse(courseId, "GL-DEVOPS", 3, 3, 0, true));

        mvc.perform(get("/api/enrollments/" + id).with(token(me, "STUDENT", "t")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/enrollments/" + id + "/cancel").with(token(me, "STUDENT", "t")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(post("/api/enrollments/" + id + "/cancel").with(token(me, "LECTURER", "t")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/enrollments/courses/" + courseId + "/availability").with(token(me, "STUDENT", "t")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.full").value(true))
                .andExpect(jsonPath("$.remaining").value(0));
        mvc.perform(get("/api/enrollments/not-a-uuid").with(token(me, "ADMIN", "t")))
                .andExpect(status().isBadRequest());
        verify(enrollmentService).cancel(eq(id), any(CurrentUser.class));
    }

    private static RequestPostProcessor token(UUID subject, String role, String value) {
        return jwt().jwt(j -> j.tokenValue(value).subject(subject.toString()).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
