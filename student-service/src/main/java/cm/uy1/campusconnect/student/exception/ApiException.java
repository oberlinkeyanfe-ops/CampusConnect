package cm.uy1.campusconnect.student.exception;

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

    public static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND", "Etudiant introuvable");
    }

    public static ApiException emailAlreadyUsed(String email) {
        return new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_USED",
                "Un etudiant est deja enregistre avec l'adresse " + email);
    }

    public static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Vous ne pouvez consulter que votre propre profil");
    }
}
