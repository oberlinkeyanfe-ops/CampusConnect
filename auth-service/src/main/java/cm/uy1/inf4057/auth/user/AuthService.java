package cm.uy1.inf4057.auth.user;

import cm.uy1.inf4057.auth.outbox.OutboxService;
import cm.uy1.inf4057.auth.outbox.UserRegisteredEvent;
import cm.uy1.inf4057.auth.security.JwtService;
import cm.uy1.inf4057.auth.web.LoginRequest;
import cm.uy1.inf4057.auth.web.RegisterRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final OutboxService outboxService;
    private final AccountService accounts;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            OutboxService outboxService,
            AccountService accounts) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.outboxService = outboxService;
        this.accounts = accounts;
    }

    @Transactional
    public String register(RegisterRequest request) {
        accounts.requireSelfRegistration();
        String email = normalizeEmail(request.email());

        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cette adresse email est déjà utilisée"
            );
        }

        String password = request.password();

        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Le mot de passe dépasse la limite autorisée"
            );
        }

        User user = new User(
                email,
                passwordEncoder.encode(password),
                request.firstName().trim(),
                request.lastName().trim(),
                Role.STUDENT
        );

        User savedUser = userRepository.save(user);

        UserRegisteredEvent event = new UserRegisteredEvent(
                savedUser.getId(),
                savedUser.getEmail(),
                savedUser.getFirstName(),
                savedUser.getLastName(),
                savedUser.getRole().name(),
                Instant.now()
        );

        outboxService.save(
                savedUser.getId(),
                "user.registered",
                event
        );

        return jwtService.generateToken(savedUser);
    }

    @Transactional(readOnly = true)
    public String login(LoginRequest request) {
        User user = accounts.findByIdentifier(request.email())
                .orElseThrow(AuthService::badCredentials);

        if (user.isEnabled() && user.isPendingActivation()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Compte non activé : définissez d'abord votre mot de passe"
            );
        }
        if (!user.isEnabled()
                || !passwordEncoder.matches(
                        request.password(),
                        user.getPasswordHash())) {
            throw badCredentials();
        }

        return jwtService.generateToken(user);
    }

    private static ResponseStatusException badCredentials() {
        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Identifiants incorrects"
        );
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
