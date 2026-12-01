package cm.uy1.campusconnect.enrollment.exception;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public static ApiException enrollmentNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "ENROLLMENT_NOT_FOUND", "Inscription introuvable");
    }

    public static ApiException courseFull(String courseCode) {
        return new ApiException(HttpStatus.CONFLICT, "COURSE_FULL",
                "Le cours " + courseCode + " est complet : plus aucune place disponible");
    }

    public static ApiException alreadyEnrolled() {
        return new ApiException(HttpStatus.CONFLICT, "ALREADY_ENROLLED", "L'etudiant est deja inscrit a ce cours");
    }

    public static ApiException alreadyCancelled() {
        return new ApiException(HttpStatus.CONFLICT, "ALREADY_CANCELLED", "Cette inscription est deja annulee");
    }

    public static ApiException courseClosed(String courseCode) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "COURSE_CLOSED",
                "Le cours " + courseCode + " n'accepte plus d'inscriptions");
    }

    public static ApiException studentNotActive(String status) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "STUDENT_NOT_ACTIVE",
                "Le dossier etudiant n'est pas actif (statut " + status + ")");
    }

    public static ApiException studentProfileNotFound() {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "STUDENT_PROFILE_NOT_FOUND",
                "Aucun dossier etudiant n'est rattache a ce compte");
    }

    public static ApiException courseNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "COURSE_NOT_FOUND", "Cours introuvable");
    }

    public static ApiException studentRequired() {
        return new ApiException(HttpStatus.BAD_REQUEST, "STUDENT_REQUIRED",
                "Indiquez l'etudiant (studentId = identifiant de son compte) a inscrire");
    }

    public static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                "Vous ne pouvez gerer que vos propres inscriptions");
    }

    public static ApiException upstreamUnavailable(String service) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "UPSTREAM_UNAVAILABLE",
                "Le " + service + " ne repond pas, reessayez dans quelques instants");
    }
}
