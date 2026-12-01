package cm.uy1.campusconnect.enrollment.client;

import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import cm.uy1.campusconnect.enrollment.config.ClientsProperties;
import cm.uy1.campusconnect.enrollment.exception.ApiException;

/** Appels au Student Service, avec le jeton de l'utilisateur relaye (pas de compte technique). */
@Component
public class StudentClient {

    static final String SERVICE = "Service Etudiant";

    private final RestClient restClient;

    // Constructeur utilise par Spring ; l'autre sert aux tests unitaires.
    @Autowired
    public StudentClient(ObjectProvider<RestClient.Builder> builders, ClientsProperties properties) {
        this(builders.getObject(), properties);
    }

    StudentClient(RestClient.Builder builder, ClientsProperties properties) {
        this.restClient = RestClients.create(builder, properties.studentService().url(), properties);
    }

    /** Dossier de l'etudiant connecte (jeton STUDENT). */
    public StudentProfile me(String bearerToken) {
        return get("/api/students/me", bearerToken);
    }

    /** Dossier d'un etudiant par l'identifiant de son compte (jeton ADMIN ou LECTURER). */
    public StudentProfile byUserId(UUID userId, String bearerToken) {
        return get("/api/students/by-user/" + userId, bearerToken);
    }

    private StudentProfile get(String path, String bearerToken) {
        return RestClients.call(SERVICE, () -> restClient.get().uri(path)
                .headers(h -> h.setBearerAuth(bearerToken))
                .retrieve()
                .onStatus(s -> s.value() == HttpStatus.NOT_FOUND.value(), (req, res) -> {
                    throw ApiException.studentProfileNotFound();
                })
                .body(StudentProfile.class));
    }
}
