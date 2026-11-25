package cm.uy1.campusconnect.student.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "student")
public record StudentProperties(String matriculePrefix, Messaging messaging, String publicBaseUrl, Cmm cmm) {

    public StudentProperties {
        if (publicBaseUrl == null || publicBaseUrl.isBlank()) {
            publicBaseUrl = "http://localhost:3000";
        }
        if (cmm == null) {
            cmm = new Cmm(60);
        }
    }

    public record Messaging(String queue) {
    }

    /** Score minimal (sur 100) pour qu'un domaine cle soit considere comme satisfait. */
    public record Cmm(int satisfactionThreshold) {
    }
}
