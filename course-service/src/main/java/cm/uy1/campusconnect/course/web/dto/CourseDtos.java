package cm.uy1.campusconnect.course.web.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;

import cm.uy1.campusconnect.course.domain.Course;
import cm.uy1.campusconnect.course.domain.CourseStatus;
import cm.uy1.campusconnect.course.domain.Level;
import cm.uy1.campusconnect.course.domain.Semester;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Contrats d'entree / sortie du catalogue. */
public final class CourseDtos {

    private CourseDtos() {
    }

    public record CreateCourseRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9-]{3,20}$", message = "3 a 20 caracteres : lettres, chiffres ou tiret")
            String code,
            @NotBlank @Size(min = 3, max = 150) String title,
            @Size(max = 1000) String description,
            @NotNull @Min(1) @Max(30) Integer credits,
            @NotNull Semester semester,
            @NotNull Level level,
            @Size(max = 100) String program,
            @NotNull @Min(1) @Max(5000) Integer capacity,
            UUID lecturerId,
            @Size(max = 150) String lecturerName) {
    }

    public record UpdateCourseRequest(
            @NotBlank @Size(min = 3, max = 150) String title,
            @Size(max = 1000) String description,
            @NotNull @Min(1) @Max(30) Integer credits,
            @NotNull Semester semester,
            @NotNull Level level,
            @Size(max = 100) String program,
            @NotNull @Min(1) @Max(5000) Integer capacity,
            @NotNull CourseStatus status) {
    }

    public record AssignLecturerRequest(
            @NotNull UUID lecturerId,
            @NotBlank @Size(max = 150) String lecturerName) {
    }

    public record CourseResponse(
            UUID id,
            String code,
            String title,
            String description,
            int credits,
            Semester semester,
            Level level,
            String program,
            int capacity,
            UUID lecturerId,
            String lecturerName,
            CourseStatus status,
            Instant createdAt,
            Instant updatedAt) {

        public static CourseResponse from(Course c) {
            return new CourseResponse(c.getId(), c.getCode(), c.getTitle(), c.getDescription(), c.getCredits(),
                    c.getSemester(), c.getLevel(), c.getProgram(), c.getCapacity(), c.getLecturerId(),
                    c.getLecturerName(), c.getStatus(), c.getCreatedAt(), c.getUpdatedAt());
        }
    }

    public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

        public static <T> PageResponse<T> of(Page<T> page) {
            return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                    page.getTotalElements(), page.getTotalPages());
        }
    }
}
