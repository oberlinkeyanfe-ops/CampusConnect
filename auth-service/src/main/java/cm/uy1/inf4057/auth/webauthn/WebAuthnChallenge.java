package cm.uy1.inf4057.auth.webauthn;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "webauthn_challenges",
    indexes = {
        @Index(name = "idx_webauthn_challenges_expiration", columnList = "expires_at"),
        @Index(name = "idx_webauthn_challenges_email", columnList = "email")
    }
)
public class WebAuthnChallenge {

    public enum Purpose {
        REGISTRATION,
        LOGIN,
        ENROLLMENT
    }

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Purpose purpose;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(name = "options_json", nullable = false, columnDefinition = "TEXT")
    private String optionsJson;

    @Column(name = "first_name", length = 80)
    private String firstName;

    @Column(name = "last_name", length = 80)
    private String lastName;

    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    @Column(name = "user_handle", length = 128)
    private String userHandle;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected WebAuthnChallenge() {
    }

    public WebAuthnChallenge(
            UUID id,
            Purpose purpose,
            String email,
            String optionsJson,
            String firstName,
            String lastName,
            String passwordHash,
            String userHandle,
            Instant expiresAt) {
        this.id = id;
        this.purpose = purpose;
        this.email = email;
        this.optionsJson = optionsJson;
        this.firstName = firstName;
        this.lastName = lastName;
        this.passwordHash = passwordHash;
        this.userHandle = userHandle;
        this.expiresAt = expiresAt;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Purpose getPurpose() {
        return purpose;
    }

    public String getEmail() {
        return email;
    }

    public String getOptionsJson() {
        return optionsJson;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getUserHandle() {
        return userHandle;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
