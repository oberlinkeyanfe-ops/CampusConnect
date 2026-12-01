package cm.uy1.campusconnect.course.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "messaging")
public record MessagingProperties(String exchange, RoutingKeys routingKeys) {

    public record RoutingKeys(String enrollmentCreated, String enrollmentCancelled) {
    }
}
