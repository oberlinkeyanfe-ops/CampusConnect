package cm.uy1.campusconnect.student.web.dto;

import java.time.LocalDate;
import java.util.UUID;

import cm.uy1.campusconnect.student.domain.Gender;
import cm.uy1.campusconnect.student.domain.Level;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateStudentRequest(
        UUID userId,
        @NotBlank @Size(max = 80) String firstName,
        @NotBlank @Size(max = 80) String lastName,
        @NotBlank @Email @Size(max = 150) String email,
        @Pattern(regexp = "^\\+?[0-9 ]{8,20}$", message = "numero de telephone invalide") String phone,
        @Past LocalDate dateOfBirth,
        Gender gender,
        @Size(max = 100) String program,
        @NotNull Level level) {
}
