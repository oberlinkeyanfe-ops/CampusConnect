package cm.uy1.campusconnect.student.admission;

import java.time.Instant;
import java.util.UUID;

/** Demande au service d'authentification d'ouvrir le compte d'un étudiant admis. */
public interface AccountProvisioner {

    void provision(AdmissionAccepted event);

    /** Événement admission.accepted : le compte reste inactif tant que le mot de passe n'est pas défini. */
    record AdmissionAccepted(UUID userId, String email, String firstName, String lastName, String matricule,
                             String activationHash, Instant occurredAt) {
    }
}
