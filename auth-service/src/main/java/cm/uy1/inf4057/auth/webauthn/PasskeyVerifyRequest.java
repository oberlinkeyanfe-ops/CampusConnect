package cm.uy1.inf4057.auth.webauthn;

import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.constraints.NotNull;

/**
 * Réponse de l'authentificateur renvoyée par le navigateur.
 *
 * <p>{@code credential} est le résultat de {@code PublicKeyCredential.toJSON()}. Il est accepté
 * indifféremment sous forme d'objet JSON ou de chaîne contenant ce JSON : les deux formes
 * circulent selon la bibliothèque utilisée côté client.
 */
public record PasskeyVerifyRequest(
        @NotNull UUID challengeId,
        @NotNull JsonNode credential
) {

    /** JSON de la réponse WebAuthn, quelle que soit la forme reçue. */
    public String credentialJson() {
        return credential.isTextual() ? credential.asText() : credential.toString();
    }
}
