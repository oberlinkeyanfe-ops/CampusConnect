package cm.uy1.campusconnect.enrollment.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Adresses des services appeles en REST et delais maximaux (un service lent ne bloque pas les threads). */
@ConfigurationProperties(prefix = "clients")
public record ClientsProperties(Endpoint studentService, Endpoint courseService, Duration connectTimeout,
                                Duration readTimeout) {

    public record Endpoint(String url) {
    }
}
