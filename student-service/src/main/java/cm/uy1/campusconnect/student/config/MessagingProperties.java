package cm.uy1.campusconnect.student.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "messaging")
public record MessagingProperties(String exchange, RoutingKeys routingKeys) {

    public record RoutingKeys(String userRegistered, String admissionAccepted) {
    }
}
