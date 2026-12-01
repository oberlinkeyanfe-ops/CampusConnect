package cm.uy1.campusconnect.course.web.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import cm.uy1.campusconnect.course.domain.Semester;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Notes et suivi de la performance des etudiants par cours. */
public final class PerformanceDtos {

    private PerformanceDtos() {
    }

    public record GradeRequest(
            @NotNull @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal continuousAssessment,
            @NotNull @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal practicalWork,
            @NotNull @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal exam,
            @Size(max = 500) String comment) {
    }

    /** Ligne du releve d'un cours : null pour les notes d'un etudiant inscrit mais pas encore note. */
    public record StudentPerformance(
            UUID studentId,
            String matricule,
            String studentName,
            BigDecimal continuousAssessment,
            BigDecimal practicalWork,
            BigDecimal exam,
            BigDecimal finalMark,
            String band,
            String mention,
            Boolean passed,
            Integer rank,
            String comment,
            Instant recordedAt) {
    }

    public record CoursePerformance(
            UUID courseId,
            String courseCode,
            String courseTitle,
            String lecturerName,
            int enrolled,
            int graded,
            BigDecimal average,
            BigDecimal median,
            BigDecimal min,
            BigDecimal max,
            BigDecimal passRate,
            BigDecimal passMark,
            Map<String, Long> distribution,
            int atRisk,
            List<StudentPerformance> students) {
    }

    public record MyCourseGrade(
            UUID courseId,
            String courseCode,
            String courseTitle,
            int credits,
            Semester semester,
            BigDecimal continuousAssessment,
            BigDecimal practicalWork,
            BigDecimal exam,
            BigDecimal finalMark,
            String band,
            String mention,
            Boolean passed) {
    }

    /** Releve personnel : moyenne ponderee par les credits sur les cours deja notes. */
    public record MyGrades(
            UUID studentId,
            int creditsAttempted,
            int creditsEarned,
            BigDecimal weightedAverage,
            List<MyCourseGrade> courses) {
    }
}
