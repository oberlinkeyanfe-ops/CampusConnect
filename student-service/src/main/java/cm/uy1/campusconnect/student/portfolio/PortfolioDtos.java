package cm.uy1.campusconnect.student.portfolio;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Objets echanges par l'API du profil enrichi (presentation, competences, parcours). */
public final class PortfolioDtos {

    private PortfolioDtos() {
    }

    public record PresentationRequest(
            @Size(max = 120) String headline,
            @Size(max = 1000) String bio,
            @Size(max = 15, message = "15 competences au maximum") List<@NotBlank @Size(max = 40) String> skills) {
    }

    public record ExperienceRequest(
            @NotNull ExperienceType type,
            @NotBlank @Size(max = 120) String title,
            @Size(max = 120) String organization,
            @NotNull @PastOrPresent LocalDate startDate,
            LocalDate endDate,
            @Size(max = 600) String description,
            @Size(max = 200) @Pattern(regexp = "^(https?://\\S+)?$", message = "lien http(s) invalide") String link) {

        @AssertTrue(message = "la date de fin doit suivre la date de debut")
        public boolean isPeriodValid() {
            return startDate == null || endDate == null || !endDate.isBefore(startDate);
        }
    }

    public record ExperienceResponse(UUID id, ExperienceType type, String title, String organization,
                                     LocalDate startDate, LocalDate endDate, String description, String link) {

        static ExperienceResponse from(Experience e) {
            return new ExperienceResponse(e.getId(), e.getType(), e.getTitle(), e.getOrganization(),
                    e.getStartDate(), e.getEndDate(), e.getDescription(), e.getLink());
        }
    }

    public record PortfolioResponse(String headline, String bio, List<String> skills, List<ExperienceResponse> experiences) {
    }
}
