package cm.uy1.campusconnect.student.cmm;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Objets echanges par l'API du modele de maturite. */
public final class CmmDtos {

    private CmmDtos() {
    }

    public record LevelView(int rank, String code, String label, String description, List<KpaView> keyProcessAreas) {
    }

    public record KpaView(String code, String title, String description, int level) {
    }

    public record CourseView(String code, String title, String description) {
    }

    public record ModelResponse(int satisfactionThreshold, List<LevelView> levels, List<CourseView> courses) {
    }

    public record AssessmentRequest(
            @NotEmpty Map<KeyProcessArea, @NotNull @Min(0) @Max(100) Integer> scores,
            @Size(max = 500) String comment) {
    }

    public record KpaScore(String code, String title, int level, Integer score, boolean satisfied, String comment) {
    }

    public record CourseMaturity(
            String courseCode,
            String courseTitle,
            int level,
            String levelLabel,
            int progressToNextLevel,
            List<KpaScore> keyProcessAreas,
            Instant lastAssessedAt) {
    }

    public record StudentSummary(UUID id, String matricule, String firstName, String lastName, String program, String level) {
    }

    public record CmmProfile(
            StudentSummary student,
            int overallLevel,
            String overallLabel,
            double averageLevel,
            List<CourseMaturity> courses) {
    }

    public record QrPayload(String url, String token) {
    }
}
