package cm.uy1.inf4057.auth.user;

import cm.uy1.inf4057.auth.security.JwtService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Comptes ouverts par l'administration (étudiants admis, enseignants, scolarité) et leur
 * activation : le titulaire définit lui-même son mot de passe à l'aide d'un code à usage unique.
 */
@Service
public class AccountService {

    public static final String STAFF_DOMAIN = "personnel.campus-connect.com";

    private static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final boolean selfRegistration;

    public AccountService(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            @Value("${auth.self-registration:false}") boolean selfRegistration) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.selfRegistration = selfRegistration;
    }

    public void requireSelfRegistration() {
        if (!selfRegistration) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "L'inscription libre est fermée : déposez une demande d'admission"
            );
        }
    }

    /** Recherche par adresse e-mail ou par matricule. */
    @Transactional(readOnly = true)
    public Optional<User> findByIdentifier(String identifier) {
        String value = identifier == null ? "" : identifier.trim();
        if (value.contains("@")) {
            return users.findByEmail(value.toLowerCase(Locale.ROOT));
        }
        return users.findByMatricule(value.toUpperCase(Locale.ROOT));
    }

    /** Étudiant admis : identifiant, adresse et matricule sont fixés par le service étudiant. */
    @Transactional
    public boolean provisionStudent(UUID id, String email, String firstName, String lastName,
                                    String matricule, String activationHash) {
        if (users.existsById(id) || users.existsByEmail(email)) {
            return false;
        }
        users.save(User.pending(id, email, firstName, lastName, Role.STUDENT, matricule, activationHash));
        return true;
    }

    /** Enseignant ou membre de la scolarité. Le code d'activation n'est renvoyé qu'ici. */
    @Transactional
    public CreatedAccount createStaff(String firstName, String lastName, Role role) {
        if (role == Role.STUDENT) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Un étudiant obtient son compte par une demande d'admission"
            );
        }
        String code = generateCode();
        User user = users.save(User.pending(null, staffEmail(firstName, lastName),
                firstName.trim(), lastName.trim(), role, null, hash(code)));
        return new CreatedAccount(user, code);
    }

    @Transactional
    public CreatedAccount resetActivation(UUID id) {
        User user = users.findById(id).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Compte introuvable"));
        String code = generateCode();
        user.resetActivation(hash(code));
        return new CreatedAccount(users.save(user), code);
    }

    @Transactional
    public User setEnabled(UUID id, boolean enabled, UUID actor) {
        if (id.equals(actor) && !enabled) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Vous ne pouvez pas désactiver votre propre compte");
        }
        User user = users.findById(id).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Compte introuvable"));
        user.setEnabled(enabled);
        return users.save(user);
    }

    @Transactional(readOnly = true)
    public List<User> staff() {
        return users.findByRoleInOrderByLastNameAscFirstNameAsc(List.of(Role.LECTURER, Role.ADMIN));
    }

    /**
     * Première connexion : le code d'activation et le nouveau mot de passe ouvrent le compte.
     * Les échecs ne sont pas annulés par la transaction, pour que le blocage après cinq essais tienne.
     */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public String activate(String identifier, String code, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Le mot de passe dépasse la limite autorisée");
        }
        User user = findByIdentifier(identifier)
                .filter(User::isEnabled)
                .filter(User::isPendingActivation)
                .orElseThrow(AccountService::activationRefused);

        if (user.isActivationLocked()) {
            throw new ResponseStatusException(
                    HttpStatus.LOCKED,
                    "Trop d'essais : demandez un nouveau code à la scolarité"
            );
        }
        boolean matches = user.getActivationHash() != null && MessageDigest.isEqual(
                user.getActivationHash().getBytes(StandardCharsets.UTF_8),
                hash(code).getBytes(StandardCharsets.UTF_8));
        if (!matches) {
            user.recordFailedActivation();
            users.save(user);
            throw activationRefused();
        }
        user.activate(passwordEncoder.encode(password));
        return jwtService.generateToken(users.save(user));
    }

    /** Même réponse pour un compte inconnu, déjà activé ou un mauvais code. */
    private static ResponseStatusException activationRefused() {
        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Identifiant ou code d'activation incorrect, ou compte déjà activé"
        );
    }

    private String staffEmail(String firstName, String lastName) {
        String base = slug(firstName) + "." + slug(lastName);
        String candidate = base + "@" + STAFF_DOMAIN;
        for (int n = 2; users.existsByEmail(candidate); n++) {
            candidate = base + n + "@" + STAFF_DOMAIN;
        }
        return candidate;
    }

    static String slug(String value) {
        String ascii = Normalizer.normalize(value.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String slug = ascii.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return slug.isEmpty() ? "compte" : slug;
    }

    static String generateCode() {
        StringBuilder code = new StringBuilder(14);
        for (int i = 0; i < 12; i++) {
            if (i > 0 && i % 4 == 0) {
                code.append('-');
            }
            code.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        }
        return code.toString();
    }

    /** Même empreinte que le service étudiant : SHA-256 du code sans tirets ni espaces, en majuscules. */
    public static String hash(String code) {
        String normalized = code == null ? "" : code.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(normalized.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    public record CreatedAccount(User user, String activationCode) {
    }
}
