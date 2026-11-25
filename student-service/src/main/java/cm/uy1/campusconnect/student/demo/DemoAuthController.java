package cm.uy1.campusconnect.student.demo;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import cm.uy1.campusconnect.student.domain.Student;
import cm.uy1.campusconnect.student.repository.StudentRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Connexion de demonstration, en attendant le branchement de l'Auth Service.
 * Comptes proposes : un administrateur, un enseignant et les etudiants rattaches a un compte.
 */
@RestController
@RequestMapping("/api/demo")
@Profile("demo")
public class DemoAuthController {

    static final DemoAccount ADMIN = new DemoAccount(UUID.fromString("00000000-0000-4000-8000-000000000001"),
            "ADMIN", "scolarite@campusconnect.cm", "Service de la scolarité", "Scolarité");
    static final DemoAccount LECTURER = new DemoAccount(UUID.fromString("00000000-0000-4000-8000-000000000002"),
            "LECTURER", "enseignant@campusconnect.cm", "Pr. Nkoulou", "INF4057");

    private static final int MAX_STUDENT_ACCOUNTS = 8;

    private final StudentRepository students;
    private final DemoTokenIssuer issuer;

    public DemoAuthController(StudentRepository students, DemoTokenIssuer issuer) {
        this.students = students;
        this.issuer = issuer;
    }

    @GetMapping("/accounts")
    public List<DemoAccount> accounts() {
        List<DemoAccount> accounts = new ArrayList<>(List.of(ADMIN, LECTURER));
        students.findByUserIdIsNotNull(PageRequest.of(0, MAX_STUDENT_ACCOUNTS, Sort.by("lastName", "firstName")))
                .forEach(s -> accounts.add(toAccount(s)));
        return accounts;
    }

    @PostMapping("/token")
    public TokenResponse token(@Valid @RequestBody TokenRequest request) {
        DemoAccount account = resolve(request.userId());
        return new TokenResponse(issuer.issue(account), "Bearer", DemoTokenIssuer.VALIDITY.toSeconds(), account);
    }

    private DemoAccount resolve(UUID userId) {
        if (ADMIN.userId().equals(userId)) {
            return ADMIN;
        }
        if (LECTURER.userId().equals(userId)) {
            return LECTURER;
        }
        return students.findByUserId(userId)
                .map(DemoAuthController::toAccount)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compte de demonstration inconnu"));
    }

    private static DemoAccount toAccount(Student s) {
        return new DemoAccount(s.getUserId(), "STUDENT", s.getEmail(), s.getFirstName() + " " + s.getLastName(),
                s.getMatricule() + " - " + s.getLevel());
    }

    public record TokenRequest(@NotNull UUID userId) {
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresIn, DemoAccount account) {
    }
}
