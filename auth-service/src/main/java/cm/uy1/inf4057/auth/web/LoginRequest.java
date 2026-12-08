package cm.uy1.inf4057.auth.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        /** Adresse e-mail ou matricule. */
        @NotBlank
        String email,

        @NotBlank
        String password
) {}
