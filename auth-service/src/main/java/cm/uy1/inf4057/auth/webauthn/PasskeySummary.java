package cm.uy1.inf4057.auth.webauthn;

import java.time.Instant;
import java.util.UUID;

/** Vue publique d'une clé enregistrée : aucune donnée cryptographique n'est exposée. */
public record PasskeySummary(UUID id, Instant createdAt) {
}
