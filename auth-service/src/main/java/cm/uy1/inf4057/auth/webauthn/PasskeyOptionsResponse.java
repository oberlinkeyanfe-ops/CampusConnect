package cm.uy1.inf4057.auth.webauthn;

import java.util.UUID;

public record PasskeyOptionsResponse(
        UUID challengeId,
        String options
) {}
