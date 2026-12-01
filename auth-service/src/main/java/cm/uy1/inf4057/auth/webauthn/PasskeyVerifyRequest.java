package cm.uy1.inf4057.auth.webauthn;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record PasskeyVerifyRequest(
        @NotNull UUID challengeId,
        @NotBlank String credential
) {}
