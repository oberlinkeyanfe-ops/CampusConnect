package cm.uy1.inf4057.auth.webauthn;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PasskeyCredentialRepository
        extends JpaRepository<PasskeyCredential, UUID> {

    List<PasskeyCredential> findAllByUserId(UUID userId);

    Optional<PasskeyCredential> findByCredentialId(String credentialId);

    Optional<PasskeyCredential> findFirstByUserHandle(String userHandle);

    Optional<PasskeyCredential> findByCredentialIdAndUserHandle(
            String credentialId,
            String userHandle);

    boolean existsByCredentialId(String credentialId);
}
