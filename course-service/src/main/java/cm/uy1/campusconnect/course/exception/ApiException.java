package cm.uy1.campusconnect.course.exception;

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

    public static ApiException courseNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "COURSE_NOT_FOUND", "Cours introuvable");
    }

    public static ApiException codeAlreadyUsed(String code) {
        return new ApiException(HttpStatus.CONFLICT, "COURSE_CODE_ALREADY_USED",
                "Un cours existe deja avec le code " + code);
    }

    public static ApiException courseHasEnrollments() {
        return new ApiException(HttpStatus.CONFLICT, "COURSE_HAS_ENROLLMENTS",
                "Des etudiants sont inscrits a ce cours : archivez-le plutot que de le supprimer");
    }

    public static ApiException notCourseLecturer() {
        return new ApiException(HttpStatus.FORBIDDEN, "NOT_COURSE_LECTURER",
                "Seul l'enseignant affecte a ce cours (ou la scolarite) peut acceder a ses notes");
    }

    public static ApiException studentNotEnrolled() {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "STUDENT_NOT_ENROLLED",
                "Cet etudiant n'est pas inscrit a ce cours");
    }
}
