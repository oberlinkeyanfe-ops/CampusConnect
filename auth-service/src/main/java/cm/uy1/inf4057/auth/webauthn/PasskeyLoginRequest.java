package cm.uy1.inf4057.auth.webauthn;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasskeyLoginRequest(
        @NotBlank @Email @Size(max = 150) String email
) {}
