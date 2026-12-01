package cm.uy1.inf4057.auth.webauthn;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.UUID;

public interface WebAuthnChallengeRepository
        extends JpaRepository<WebAuthnChallenge, UUID> {

    long deleteByExpiresAtBefore(Instant instant);
}
