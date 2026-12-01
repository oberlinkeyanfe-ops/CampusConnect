package cm.uy1.campusconnect.enrollment.client;

import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import cm.uy1.campusconnect.enrollment.config.ClientsProperties;
import cm.uy1.campusconnect.enrollment.exception.ApiException;

/** Appels au Course Service (capacite et statut du cours), jeton de l'utilisateur relaye. */
@Component
public class CourseClient {

    static final String SERVICE = "Service Cours";

    private final RestClient restClient;

    // Constructeur utilise par Spring ; l'autre sert aux tests unitaires.
    @Autowired
    public CourseClient(ObjectProvider<RestClient.Builder> builders, ClientsProperties properties) {
        this(builders.getObject(), properties);
    }

    CourseClient(RestClient.Builder builder, ClientsProperties properties) {
        this.restClient = RestClients.create(builder, properties.courseService().url(), properties);
    }

    public CourseInfo get(UUID courseId, String bearerToken) {
        return RestClients.call(SERVICE, () -> restClient.get().uri("/api/courses/{id}", courseId)
                .headers(h -> h.setBearerAuth(bearerToken))
                .retrieve()
                .onStatus(s -> s.value() == HttpStatus.NOT_FOUND.value(), (req, res) -> {
                    throw ApiException.courseNotFound();
                })
                .body(CourseInfo.class));
    }
}
