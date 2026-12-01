package cm.uy1.inf4057.auth.web;

import cm.uy1.inf4057.auth.webauthn.PasskeyService;
import cm.uy1.inf4057.auth.webauthn.PasskeyOptionsResponse;
import cm.uy1.inf4057.auth.webauthn.PasskeyVerifyRequest;
import cm.uy1.inf4057.auth.webauthn.PasskeyLoginRequest;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth/passkey")
public class PasskeyController {

    private final PasskeyService passkeyService;

    public PasskeyController(PasskeyService passkeyService) {
        this.passkeyService = passkeyService;
    }

    @PostMapping("/register/options")
    @ResponseStatus(HttpStatus.OK)
    public PasskeyOptionsResponse registerOptions(
            @Valid @RequestBody RegisterRequest request) {
        return passkeyService.startRegistration(request);
    }

    @PostMapping("/register/verify")
    public AuthResponse registerVerify(
            @Valid @RequestBody PasskeyVerifyRequest request) {
        return passkeyService.finishRegistration(request);
    }

    @PostMapping("/login/options")
    public PasskeyOptionsResponse loginOptions(
            @Valid @RequestBody PasskeyLoginRequest request) {
        return passkeyService.startLogin(request.email());
    }

    @PostMapping("/login/verify")
    public AuthResponse loginVerify(
            @Valid @RequestBody PasskeyVerifyRequest request) {
        return passkeyService.finishLogin(request);
    }

    @PostMapping("/enroll/options")
    public PasskeyOptionsResponse enrollOptions(Authentication authentication) {
        UUID userId = UUID.fromString(authentication.getName());
        return passkeyService.startEnrollment(userId);
    }

    @PostMapping("/enroll/verify")
    public Map<String, Boolean> enrollVerify(
            @Valid @RequestBody PasskeyVerifyRequest request,
            Authentication authentication) {
        UUID userId = UUID.fromString(authentication.getName());
        passkeyService.finishEnrollment(request, userId);
        return Map.of("success", true);
    }
}
