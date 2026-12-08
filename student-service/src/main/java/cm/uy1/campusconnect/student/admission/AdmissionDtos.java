package cm.uy1.campusconnect.student.admission;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import cm.uy1.campusconnect.student.domain.Gender;
import cm.uy1.campusconnect.student.domain.Level;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AdmissionDtos {

    private AdmissionDtos() {
    }

    public record ApplyRequest(
            @NotBlank @Size(max = 80) String firstName,
            @NotBlank @Size(max = 80) String lastName,
            @NotBlank @Email @Size(max = 150) String email,
            @Pattern(regexp = "^\\+?[0-9 ]{6,20}$", message = "Numéro de téléphone invalide") String phone,
            @NotNull @Past LocalDate dateOfBirth,
            Gender gender,
            @NotBlank @Size(max = 120) String previousDiploma,
            @NotBlank @Size(max = 150) String previousInstitution,
            @Min(1980) @Max(2100) int graduationYear,
            @NotNull @DecimalMin("0.00") @DecimalMax("20.00") BigDecimal average,
            @NotBlank @Size(max = 100) String program,
            @NotNull Level level) {
    }

    /** Réponse au dépôt : le numéro de dossier n'est communiqué qu'ici. */
    public record Receipt(String code, Instant submittedAt) {
    }

    public record TrackRequest(@NotBlank String code, @NotBlank @Email String email) {
    }

    /** Ce que le candidat voit en suivant sa demande. */
    public record Tracking(AdmissionStatus status, String firstName, String program, Level level, Instant submittedAt,
                           Instant decidedAt, String reason, String matricule, String institutionalEmail) {

        static Tracking from(Admission a) {
            return new Tracking(a.getStatus(), a.getFirstName(), a.getProgram(), a.getLevel(), a.getCreatedAt(),
                    a.getDecidedAt(), a.getDecisionReason(), a.getMatricule(), a.getInstitutionalEmail());
        }
    }

    public record RejectRequest(@NotBlank @Size(max = 500) String reason) {
    }

    /** Vue de la scolarité. */
    public record AdmissionResponse(UUID id, String firstName, String lastName, String email, String phone,
                                    LocalDate dateOfBirth, Gender gender, String previousDiploma,
                                    String previousInstitution, int graduationYear, BigDecimal average, String program,
                                    Level level, AdmissionStatus status, String reason, Instant submittedAt,
                                    Instant decidedAt, String matricule, String institutionalEmail) {

        static AdmissionResponse from(Admission a) {
            return new AdmissionResponse(a.getId(), a.getFirstName(), a.getLastName(), a.getPersonalEmail(),
                    a.getPhone(), a.getDateOfBirth(), a.getGender(), a.getPreviousDiploma(),
                    a.getPreviousInstitution(), a.getGraduationYear(), a.getAverage(), a.getProgram(), a.getLevel(),
                    a.getStatus(), a.getDecisionReason(), a.getCreatedAt(), a.getDecidedAt(), a.getMatricule(),
                    a.getInstitutionalEmail());
        }
    }

    public record PendingCount(long count) {
    }
}
