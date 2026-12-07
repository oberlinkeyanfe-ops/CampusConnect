package cm.uy1.inf4057.auth.webauthn;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "webauthn_credentials",
    indexes = {
        @Index(name = "idx_webauthn_credentials_user", columnList = "user_id"),
        @Index(name = "idx_webauthn_credentials_user_handle", columnList = "user_handle")
    },
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_webauthn_credential_id", columnNames = "credential_id")
    }
)
public class PasskeyCredential {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "credential_id", nullable = false, unique = true, length = 1024)
    private String credentialId;

    @Column(name = "user_handle", nullable = false, length = 128)
    private String userHandle;

    @Column(name = "public_key_cose", nullable = false, columnDefinition = "TEXT")
    private String publicKeyCose;

    @Column(name = "signature_count", nullable = false)
    private long signatureCount;

    @Column(length = 255)
    private String transports;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PasskeyCredential() {
    }

    public PasskeyCredential(
            UUID userId,
            String credentialId,
            String userHandle,
            String publicKeyCose,
            long signatureCount,
            String transports) {
        this.userId = userId;
        this.credentialId = credentialId;
        this.userHandle = userHandle;
        this.publicKeyCose = publicKeyCose;
        this.signatureCount = signatureCount;
        this.transports = transports;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getCredentialId() {
        return credentialId;
    }

    public String getUserHandle() {
        return userHandle;
    }

    public String getPublicKeyCose() {
        return publicKeyCose;
    }

    public long getSignatureCount() {
        return signatureCount;
    }

    public String getTransports() {
        return transports;
    }

    public void setSignatureCount(long signatureCount) {
        this.signatureCount = signatureCount;
    }
}
