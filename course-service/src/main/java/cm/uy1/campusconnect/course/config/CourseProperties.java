package cm.uy1.campusconnect.course.config;

import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "course")
public record CourseProperties(Messaging messaging, Grading grading) {

    public record Messaging(String queue) {
    }

    /** Ponderation de la note finale (la somme doit valoir 1) et note de validation sur 20. */
    public record Grading(BigDecimal continuousWeight, BigDecimal practicalWeight, BigDecimal examWeight,
                          BigDecimal passMark) {
    }
}
