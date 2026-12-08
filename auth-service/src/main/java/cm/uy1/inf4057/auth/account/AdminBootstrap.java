package cm.uy1.inf4057.auth.account;

import cm.uy1.inf4057.auth.user.Role;
import cm.uy1.inf4057.auth.user.User;
import cm.uy1.inf4057.auth.user.UserRepository;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crée le premier compte de la scolarité à partir de ADMIN_EMAIL et ADMIN_PASSWORD,
 * uniquement s'il n'existe encore aucun administrateur.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public AdminBootstrap(UserRepository users, PasswordEncoder passwordEncoder,
                          @Value("${auth.bootstrap-admin.email:}") String email,
                          @Value("${auth.bootstrap-admin.password:}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.email = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        this.password = password == null ? "" : password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isEmpty() || password.isEmpty() || users.existsByRole(Role.ADMIN)) {
            return;
        }
        if (password.length() < 12) {
            log.warn("ADMIN_PASSWORD ignoré : 12 caractères au moins sont exigés");
            return;
        }
        User existing = users.findByEmail(email).orElse(null);
        if (existing != null) {
            log.warn("ADMIN_EMAIL correspond à un compte {} existant : aucun administrateur créé", existing.getRole());
            return;
        }
        users.save(new User(email, passwordEncoder.encode(password), "Service", "Scolarité", Role.ADMIN));
        log.info("Compte administrateur {} créé", email);
    }
}
