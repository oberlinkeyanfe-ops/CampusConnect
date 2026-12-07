package cm.uy1.campusconnect.course.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import cm.uy1.campusconnect.course.domain.CourseStatus;
import cm.uy1.campusconnect.course.domain.Level;
import cm.uy1.campusconnect.course.domain.Semester;
import cm.uy1.campusconnect.course.exception.ApiException;
import cm.uy1.campusconnect.course.security.CurrentUser;
import cm.uy1.campusconnect.course.security.SecurityConfig;
import cm.uy1.campusconnect.course.service.CourseService;
import cm.uy1.campusconnect.course.service.PerformanceService;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.CourseResponse;
import cm.uy1.campusconnect.course.web.dto.CourseDtos.PageResponse;
import cm.uy1.campusconnect.course.web.dto.PerformanceDtos.CoursePerformance;
import cm.uy1.campusconnect.course.web.dto.PerformanceDtos.MyGrades;
import cm.uy1.campusconnect.course.web.dto.PerformanceDtos.StudentPerformance;

/** Regles d'acces, validation et format des erreurs de l'API (sans base de donnees). */
@WebMvcTest(controllers = {CourseController.class, PerformanceController.class})
@Import(SecurityConfig.class)
class CourseApiSecurityTest {

    static final String VALID_COURSE = """
            {"code":"INF4057","title":"Architecture logicielle","credits":6,"semester":"S1",
             "level":"M1","capacity":120}""";

    @Autowired
    private MockMvc mvc;
    @MockBean
    private CourseService courseService;
    @MockBean
    private cm.uy1.campusconnect.course.timetable.TimetableService timetableService;
    @MockBean
    private PerformanceService performanceService;

    static CourseResponse response(UUID id) {
        return new CourseResponse(id, "INF4057", "Architecture logicielle", null, 6, Semester.S1, Level.M1,
                "Informatique", 120, null, null, CourseStatus.ACTIVE, Instant.now(), Instant.now());
    }

    @Test
    void anonymousCallsAreRejected() throws Exception {
        mvc.perform(get("/api/courses")).andExpect(status().isUnauthorized());
        verifyNoInteractions(courseService);
    }

    @Test
    void everyAuthenticatedUserBrowsesCatalogue() throws Exception {
        UUID id = UUID.randomUUID();
        when(courseService.search(any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageResponse<>(List.of(response(id)), 0, 20, 1, 1));
        when(courseService.get(id)).thenReturn(response(id));
        when(courseService.getByCode("inf4057")).thenReturn(response(id));

        mvc.perform(get("/api/courses").param("level", "M1").param("size", "500").with(student(UUID.randomUUID())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].code").value("INF4057"));
        mvc.perform(get("/api/courses/" + id).with(student(UUID.randomUUID())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacity").value(120));
        mvc.perform(get("/api/courses/code/inf4057").with(lecturer(UUID.randomUUID())))
                .andExpect(status().isOk());
    }

    @Test
    void onlyAdminManagesCatalogue() throws Exception {
        UUID id = UUID.randomUUID();
        when(courseService.create(any())).thenReturn(response(id));

        mvc.perform(post("/api/courses").with(lecturer(UUID.randomUUID()))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_COURSE))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/courses").with(student(UUID.randomUUID()))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_COURSE))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/courses").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_COURSE))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/api/courses/" + id)));
        mvc.perform(delete("/api/courses/" + id).with(lecturer(UUID.randomUUID())))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/courses/" + id).with(admin())).andExpect(status().isNoContent());
        verify(courseService).delete(id);
    }

    @Test
    void adminUpdatesCourseAndAssignsLecturer() throws Exception {
        UUID id = UUID.randomUUID();
        UUID lecturer = UUID.randomUUID();
        when(courseService.update(eq(id), any())).thenReturn(response(id));
        when(courseService.assignLecturer(eq(id), any())).thenReturn(response(id));
        when(courseService.unassignLecturer(id)).thenReturn(response(id));

        mvc.perform(put("/api/courses/" + id).with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Architecture","credits":6,"semester":"S1","level":"M1",
                                 "capacity":100,"status":"ARCHIVED"}"""))
                .andExpect(status().isOk());
        mvc.perform(put("/api/courses/" + id + "/lecturer").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lecturerId\":\"" + lecturer + "\",\"lecturerName\":\"Pr. Nkoulou\"}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/courses/" + id + "/lecturer").with(lecturer(lecturer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lecturerId\":\"" + lecturer + "\",\"lecturerName\":\"Moi\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/courses/" + id + "/lecturer").with(admin())).andExpect(status().isOk());
    }

    @Test
    void invalidCourseIsRejectedWithFieldErrors() throws Exception {
        mvc.perform(post("/api/courses").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"x y\",\"title\":\"\",\"credits\":0,\"capacity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.code").exists())
                .andExpect(jsonPath("$.errors.credits").exists())
                .andExpect(jsonPath("$.errors.capacity").exists())
                .andExpect(jsonPath("$.errors.semester").exists());
        mvc.perform(post("/api/courses").with(admin()).contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        mvc.perform(get("/api/courses/not-a-uuid").with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void businessErrorsUseProblemDetails() throws Exception {
        UUID id = UUID.randomUUID();
        when(courseService.get(id)).thenThrow(ApiException.courseNotFound());
        when(courseService.update(eq(id), any())).thenThrow(new ObjectOptimisticLockingFailureException("Course", id));

        mvc.perform(get("/api/courses/" + id).with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"))
                .andExpect(jsonPath("$.type").value("https://campusconnect.cm/errors/course-not-found"));
        mvc.perform(put("/api/courses/" + id).with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Architecture","credits":6,"semester":"S1","level":"M1",
                                 "capacity":100,"status":"ACTIVE"}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_UPDATE"));
    }

    @Test
    void lecturerSeesOwnCoursesAndRecordsGrades() throws Exception {
        UUID lecturerId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        when(courseService.taughtBy(lecturerId)).thenReturn(List.of(response(courseId)));
        when(performanceService.recordGrade(eq(courseId), eq(studentId), any(), any(CurrentUser.class)))
                .thenReturn(new StudentPerformance(studentId, "26CC00004", "Daniel", BigDecimal.TEN, BigDecimal.TEN,
                        BigDecimal.TEN, BigDecimal.TEN, "D", "Passable", true, null, null, Instant.now()));
        when(performanceService.coursePerformance(eq(courseId), any(CurrentUser.class)))
                .thenReturn(new CoursePerformance(courseId, "INF4057", "Architecture", "Pr. Nkoulou", 1, 1,
                        BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN, new BigDecimal("100.0"),
                        BigDecimal.TEN, Map.of("D", 1L), 0, List.of()));

        mvc.perform(get("/api/courses/mine").with(lecturer(lecturerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("INF4057"));
        mvc.perform(get("/api/courses/mine").with(student(UUID.randomUUID()))).andExpect(status().isForbidden());

        mvc.perform(put("/api/courses/" + courseId + "/grades/" + studentId).with(lecturer(lecturerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"continuousAssessment\":10,\"practicalWork\":10,\"exam\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mention").value("Passable"));
        mvc.perform(get("/api/courses/" + courseId + "/performance").with(lecturer(lecturerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passRate").value(100.0));
    }

    @Test
    void gradesAreValidatedAndForbiddenToStudents() throws Exception {
        UUID courseId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        when(performanceService.recordGrade(eq(courseId), eq(studentId), any(), any(CurrentUser.class)))
                .thenThrow(new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "STUDENT_NOT_ENROLLED", "non inscrit"));

        mvc.perform(put("/api/courses/" + courseId + "/grades/" + studentId).with(lecturer(UUID.randomUUID()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"continuousAssessment\":21,\"practicalWork\":-1,\"exam\":12.345}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.continuousAssessment").exists())
                .andExpect(jsonPath("$.errors.practicalWork").exists())
                .andExpect(jsonPath("$.errors.exam").exists());
        mvc.perform(put("/api/courses/" + courseId + "/grades/" + studentId).with(student(studentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"continuousAssessment\":20,\"practicalWork\":20,\"exam\":20}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(put("/api/courses/" + courseId + "/grades/" + studentId).with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"continuousAssessment\":12,\"practicalWork\":12,\"exam\":12}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("STUDENT_NOT_ENROLLED"));
    }

    @Test
    void studentReadsOnlyOwnTranscript() throws Exception {
        UUID studentId = UUID.randomUUID();
        when(performanceService.studentGrades(studentId))
                .thenReturn(new MyGrades(studentId, 6, 6, new BigDecimal("15.00"), List.of()));

        mvc.perform(get("/api/courses/me/grades").with(student(studentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weightedAverage").value(15.00));
        mvc.perform(get("/api/courses/students/" + studentId + "/grades").with(student(studentId)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/courses/students/" + studentId + "/grades").with(lecturer(UUID.randomUUID())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creditsEarned").value(6));
        mvc.perform(get("/api/courses/me/grades").with(admin())).andExpect(status().isForbidden());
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
