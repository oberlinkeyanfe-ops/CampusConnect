package cm.uy1.inf4057.auth.user;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "users",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_users_email", columnNames = "email")
    },
    indexes = {
        @Index(name = "idx_users_role", columnList = "role"),
        @Index(name = "idx_users_enabled", columnList = "enabled")
    }
)
public class User {

    public static final int MAX_ACTIVATION_ATTEMPTS = 5;

    @Id
    private UUID id;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(length = 20)
    private String matricule;

    /** Empreinte SHA-256 du code d'activation ; nulle une fois le mot de passe défini. */
    @Column(name = "activation_hash", length = 64)
    private String activationHash;

    @Column(name = "activation_attempts", nullable = false)
    private int activationAttempts;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected User() {
    }

    public User(String email, String passwordHash,
                String firstName, String lastName, Role role) {
        this.id = UUID.randomUUID();
        this.email = email;
        this.passwordHash = passwordHash;
        this.firstName = firstName;
        this.lastName = lastName;
        this.role = role;
        this.enabled = true;
    }

    /** Compte ouvert par l'administration, à activer par son titulaire. */
    public static User pending(UUID id, String email, String firstName, String lastName, Role role,
                               String matricule, String activationHash) {
        User user = new User(email, null, firstName, lastName, role);
        if (id != null) {
            user.id = id;
        }
        user.matricule = matricule;
        user.activationHash = activationHash;
        return user;
    }

    public boolean isPendingActivation() {
        return passwordHash == null;
    }

    public boolean isActivationLocked() {
        return activationAttempts >= MAX_ACTIVATION_ATTEMPTS;
    }

    public void recordFailedActivation() {
        activationAttempts++;
    }

    public void activate(String passwordHash) {
        this.passwordHash = passwordHash;
        this.activationHash = null;
        this.activationAttempts = 0;
    }

    /** Nouveau code d'activation, remis par l'administration. */
    public void resetActivation(String activationHash) {
        this.passwordHash = null;
        this.activationHash = activationHash;
        this.activationAttempts = 0;
    }

    public String getMatricule() {
        return matricule;
    }

    public String getActivationHash() {
        return activationHash;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public Role getRole() {
        return role;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
