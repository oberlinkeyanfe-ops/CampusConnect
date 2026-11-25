package cm.uy1.campusconnect.student.web.dto;

import java.time.LocalDate;

import cm.uy1.campusconnect.student.domain.Gender;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;

/**
 * Champs qu'un etudiant peut modifier lui-meme. Le niveau, la filiere et le statut
 * restent sous le controle de l'administration.
 */
public record UpdateMyProfileRequest(
        @Pattern(regexp = "^\\+?[0-9 ]{8,20}$", message = "numero de telephone invalide") String phone,
        @Past LocalDate dateOfBirth,
        Gender gender) {
}
