package cm.uy1.inf4057.auth.web;

import cm.uy1.inf4057.auth.user.AccountService;
import cm.uy1.inf4057.auth.user.AccountService.CreatedAccount;
import cm.uy1.inf4057.auth.user.Role;
import cm.uy1.inf4057.auth.user.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Activation d'un compte par son titulaire, et gestion des comptes du personnel par la scolarité. */
@RestController
@RequestMapping("/api/auth")
public class AccountController {

    private final AccountService accounts;

    public AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping("/activate")
    public AuthResponse activate(@Valid @RequestBody ActivateRequest request) {
        return new AuthResponse(accounts.activate(request.identifier(), request.code(), request.password()));
    }

    @GetMapping("/accounts")
    public List<AccountResponse> staff() {
        return accounts.staff().stream().map(AccountResponse::from).toList();
    }

    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    public NewAccountResponse create(@Valid @RequestBody CreateAccountRequest request) {
        return NewAccountResponse.from(accounts.createStaff(request.firstName(), request.lastName(), request.role()));
    }

    @PostMapping("/accounts/{id}/activation-code")
    public NewAccountResponse resetActivation(@PathVariable UUID id) {
        return NewAccountResponse.from(accounts.resetActivation(id));
    }

    @PutMapping("/accounts/{id}/enabled")
    public AccountResponse setEnabled(@PathVariable UUID id, @Valid @RequestBody EnabledRequest request,
                                      Authentication authentication) {
        return AccountResponse.from(accounts.setEnabled(id, request.enabled(),
                UUID.fromString(authentication.getName())));
    }

    public record ActivateRequest(
            @NotBlank String identifier,
            @NotBlank String code,
            @NotBlank @Size(min = 8, max = 72) String password) {
    }

    public record CreateAccountRequest(
            @NotBlank @Size(max = 80) String firstName,
            @NotBlank @Size(max = 80) String lastName,
            @NotNull Role role) {
    }

    public record EnabledRequest(@NotNull Boolean enabled) {
    }

    public record AccountResponse(UUID id, String email, String firstName, String lastName, String role,
                                  boolean enabled, boolean activated, Instant createdAt) {

        static AccountResponse from(User user) {
            return new AccountResponse(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(),
                    user.getRole().name(), user.isEnabled(), !user.isPendingActivation(), user.getCreatedAt());
        }
    }

    public record NewAccountResponse(AccountResponse account, String activationCode) {

        static NewAccountResponse from(CreatedAccount created) {
            return new NewAccountResponse(AccountResponse.from(created.user()), created.activationCode());
        }
    }
}
