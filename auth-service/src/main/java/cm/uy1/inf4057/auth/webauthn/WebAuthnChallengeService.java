package cm.uy1.inf4057.auth.webauthn;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

@Service
public class WebAuthnChallengeService {

    private final WebAuthnChallengeRepository repository;

    public WebAuthnChallengeService(WebAuthnChallengeRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public WebAuthnChallenge consume(
            UUID id,
            WebAuthnChallenge.Purpose purpose) {

        WebAuthnChallenge challenge = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Challenge introuvable ou déjà utilisé"
                ));

        if (challenge.getPurpose() != purpose
                || !challenge.getExpiresAt().isAfter(Instant.now())) {
            repository.delete(challenge);
            repository.flush();

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Challenge expiré ou invalide"
            );
        }

        repository.delete(challenge);
        repository.flush();

        return challenge;
    }
}
