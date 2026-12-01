package cm.uy1.inf4057.auth.outbox;

import java.time.Instant;
import java.util.UUID;

public record UserRegisteredEvent(
        UUID userId,
        String email,
        String firstName,
        String lastName,
        String role,
        Instant occurredAt
) {
}
