package cm.uy1.inf4057.auth.webauthn;

import cm.uy1.inf4057.auth.user.User;
import cm.uy1.inf4057.auth.user.UserRepository;
import cm.uy1.inf4057.auth.user.Role;
import cm.uy1.inf4057.auth.security.JwtService;
import cm.uy1.inf4057.auth.outbox.OutboxService;
import cm.uy1.inf4057.auth.outbox.UserRegisteredEvent;
import cm.uy1.inf4057.auth.web.RegisterRequest;
import cm.uy1.inf4057.auth.web.AuthResponse;

import com.yubico.webauthn.*;
import com.yubico.webauthn.data.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.security.SecureRandom;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class PasskeyService {

    private static final Logger log = LoggerFactory.getLogger(PasskeyService.class);

    private final long challengeTtlSeconds;
    private final RelyingParty relyingParty;
    private final UserRepository users;
    private final PasskeyCredentialRepository credentials;
    private final WebAuthnChallengeRepository challenges;
    private final WebAuthnChallengeService challengeService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final OutboxService outboxService;

    public PasskeyService(
            RelyingParty relyingParty,
            UserRepository users,
            PasskeyCredentialRepository credentials,
            WebAuthnChallengeRepository challenges,
            WebAuthnChallengeService challengeService,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            OutboxService outboxService,
            @Value("${webauthn.challenge-ttl-seconds:600}") long challengeTtlSeconds) {
        this.challengeTtlSeconds = challengeTtlSeconds;
        this.relyingParty = relyingParty;
        this.users = users;
        this.credentials = credentials;
        this.challenges = challenges;
        this.challengeService = challengeService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.outboxService = outboxService;
    }

    private String serializeOptions(Object value) {
        try {
            if (value instanceof PublicKeyCredentialCreationOptions options) {
                return options.toJson();
            }
            if (value instanceof AssertionRequest request) {
                return request.toJson();
            }
            throw new IllegalArgumentException("Type d'options WebAuthn inconnu");
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Erreur de sérialisation WebAuthn", e);
        }
    }

    @Transactional
    public PasskeyOptionsResponse startRegistration(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();

        if (users.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Cette adresse email est déjà utilisée");
        }

        if (request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Mot de passe trop long");
        }

        byte[] handle = new byte[32];
        new SecureRandom().nextBytes(handle);
        String userHandle = new ByteArray(handle).getBase64Url();

        UserIdentity identity = UserIdentity.builder()
                .name(email)
                .displayName(request.firstName() + " " + request.lastName())
                .id(new ByteArray(handle))
                .build();

        AuthenticatorSelectionCriteria selection =
                AuthenticatorSelectionCriteria.builder()
                        .residentKey(ResidentKeyRequirement.PREFERRED)
                        .userVerification(UserVerificationRequirement.REQUIRED)
                        .build();

        PublicKeyCredentialCreationOptions options =
                relyingParty.startRegistration(
                        StartRegistrationOptions.builder()
                                .user(identity)
                                .authenticatorSelection(selection)
                                .timeout(challengeTtlSeconds * 1000L)
                                .build());

        UUID challengeId = UUID.randomUUID();

        challenges.save(new WebAuthnChallenge(
                challengeId,
                WebAuthnChallenge.Purpose.REGISTRATION,
                email,
                serializeOptions(options),
                request.firstName(),
                request.lastName(),
                passwordEncoder.encode(request.password()),
                userHandle,
                Instant.now().plusSeconds(challengeTtlSeconds)
        ));

        try {
            return new PasskeyOptionsResponse(
                    challengeId,
                    options.toCredentialsCreateJson()
            );
        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Impossible de générer les options passkey");
        }
    }

    @Transactional
    public AuthResponse finishRegistration(PasskeyVerifyRequest request) {
        WebAuthnChallenge challenge = challengeService.consume(
                request.challengeId(),
                WebAuthnChallenge.Purpose.REGISTRATION);

        try {
            PublicKeyCredentialCreationOptions options =
                    PublicKeyCredentialCreationOptions.fromJson(
                            challenge.getOptionsJson());

            PublicKeyCredential<AuthenticatorAttestationResponse,
                    ClientRegistrationExtensionOutputs> response =
                    PublicKeyCredential.parseRegistrationResponseJson(
                            request.credentialJson());

            RegistrationResult result = relyingParty.finishRegistration(
                    FinishRegistrationOptions.builder()
                            .request(options)
                            .response(response)
                            .build());

            if (!result.isUserVerified()) {
                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Vérification de l'appareil non confirmée");
            }

            if (users.existsByEmail(challenge.getEmail())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Adresse email déjà utilisée");
            }

            User user = new User(
                    challenge.getEmail(),
                    challenge.getPasswordHash(),
                    challenge.getFirstName(),
                    challenge.getLastName(),
                    Role.STUDENT
            );

            user = users.save(user);

            String credentialId =
                    result.getKeyId().getId().getBase64Url();

            if (credentials.existsByCredentialId(credentialId)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Cette passkey est déjà enregistrée");
            }

            credentials.save(new PasskeyCredential(
                    user.getId(),
                    credentialId,
                    challenge.getUserHandle(),
                    result.getPublicKeyCose().getBase64Url(),
                    result.getSignatureCount(),
                    transportsOf(result)
            ));

            outboxService.save(
                    user.getId(),
                    "user.registered",
                    new UserRegisteredEvent(
                            user.getId(),
                            user.getEmail(),
                            user.getFirstName(),
                            user.getLastName(),
                            user.getRole().name(),
                            Instant.now()
                    )
            );

            return new AuthResponse(jwtService.generateToken(user));

        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            // La cause exacte (origine, RP ID, signature...) n'est jamais renvoyée au client,
            // mais sans elle un échec en production est impossible à diagnostiquer.
            log.warn("WebAuthn refusé : {}", e.toString());
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Échec de la vérification de la passkey");
        }
    }


    /**
     * Démarre l'ajout d'une passkey à un compte déjà authentifié.
     * L'identité provient du JWT, jamais d'une donnée fournie par le client.
     */
    @Transactional
    public PasskeyOptionsResponse startEnrollment(UUID authenticatedUserId) {
        User user = users.findById(authenticatedUserId)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Compte indisponible"));

        ByteArray handle = stableUserHandle(user);
        String userHandle = handle.getBase64Url();

        UserIdentity identity = UserIdentity.builder()
                .name(user.getEmail())
                .displayName(user.getFirstName() + " " + user.getLastName())
                .id(handle)
                .build();

        AuthenticatorSelectionCriteria selection =
                AuthenticatorSelectionCriteria.builder()
                        .residentKey(ResidentKeyRequirement.PREFERRED)
                        .userVerification(UserVerificationRequirement.REQUIRED)
                        .build();

        PublicKeyCredentialCreationOptions options =
                relyingParty.startRegistration(
                        StartRegistrationOptions.builder()
                                .user(identity)
                                .authenticatorSelection(selection)
                                .timeout(challengeTtlSeconds * 1000L)
                                .build());

        UUID challengeId = UUID.randomUUID();

        challenges.save(new WebAuthnChallenge(
                challengeId,
                WebAuthnChallenge.Purpose.ENROLLMENT,
                user.getEmail(),
                serializeOptions(options),
                null,
                null,
                null,
                userHandle,
                Instant.now().plusSeconds(challengeTtlSeconds)
        ));

        try {
            return new PasskeyOptionsResponse(
                    challengeId,
                    options.toCredentialsCreateJson()
            );
        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Impossible de générer les options d'enregistrement");
        }
    }

    /**
     * Termine l'ajout. Le JWT doit toujours appartenir au même utilisateur
     * que celui auquel le challenge a été délivré.
     */
    @Transactional
    public void finishEnrollment(
            PasskeyVerifyRequest request,
            UUID authenticatedUserId) {

        WebAuthnChallenge challenge = challengeService.consume(
                request.challengeId(),
                WebAuthnChallenge.Purpose.ENROLLMENT);

        User user = users.findById(authenticatedUserId)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Compte indisponible"));

        if (!user.getEmail().equalsIgnoreCase(challenge.getEmail())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Ce challenge ne correspond pas au compte connecté");
        }

        try {
            PublicKeyCredentialCreationOptions options =
                    PublicKeyCredentialCreationOptions.fromJson(
                            challenge.getOptionsJson());

            PublicKeyCredential<AuthenticatorAttestationResponse,
                    ClientRegistrationExtensionOutputs> response =
                    PublicKeyCredential.parseRegistrationResponseJson(
                            request.credentialJson());

            RegistrationResult result = relyingParty.finishRegistration(
                    FinishRegistrationOptions.builder()
                            .request(options)
                            .response(response)
                            .build());

            if (!result.isUserVerified()) {
                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Vérification de l'appareil non confirmée");
            }

            String credentialId =
                    result.getKeyId().getId().getBase64Url();

            if (credentials.existsByCredentialId(credentialId)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cette passkey est déjà enregistrée");
            }

            credentials.save(new PasskeyCredential(
                    user.getId(),
                    credentialId,
                    challenge.getUserHandle(),
                    result.getPublicKeyCose().getBase64Url(),
                    result.getSignatureCount(),
                    transportsOf(result)
            ));

        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            // La cause exacte (origine, RP ID, signature...) n'est jamais renvoyée au client,
            // mais sans elle un échec en production est impossible à diagnostiquer.
            log.warn("WebAuthn refusé : {}", e.toString());
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Échec de l'enregistrement de la passkey");
        }
    }

    /**
     * Identifiant WebAuthn de l'utilisateur ({@code user.id}).
     *
     * <p>La spécification exige qu'il désigne le compte, pas la clé : un second appareil enregistré
     * pour le même compte doit porter le même identifiant, sinon la connexion échoue dès que
     * l'authentificateur présente une autre clé que la première. On réutilise donc celui des clés
     * existantes ; à défaut, il est dérivé de l'UUID du compte, qui ne change jamais.
     */
    private ByteArray stableUserHandle(User user) {
        return credentials.findAllByUserId(user.getId()).stream()
                .findFirst()
                .map(existing -> {
                    try {
                        return ByteArray.fromBase64Url(existing.getUserHandle());
                    } catch (com.yubico.webauthn.data.exception.Base64UrlException e) {
                        throw new IllegalStateException("Identifiant WebAuthn invalide en base", e);
                    }
                })
                .orElseGet(() -> {
                    UUID id = user.getId();
                    return new ByteArray(java.nio.ByteBuffer.allocate(16)
                            .putLong(id.getMostSignificantBits())
                            .putLong(id.getLeastSignificantBits())
                            .array());
                });
    }

    /**
     * Transports annoncés par l'authentificateur (internal, hybrid, usb...), conservés pour que le
     * navigateur propose directement le bon chemin à la connexion : le téléphone par QR code
     * pour une clé créée sur un téléphone, le capteur local sinon.
     */
    private static String transportsOf(RegistrationResult result) {
        return result.getKeyId().getTransports()
                .map(set -> set.stream()
                        .map(AuthenticatorTransport::getId)
                        .collect(java.util.stream.Collectors.joining(",")))
                .orElse("");
    }

    /** Clés enregistrées pour le compte connecté : sert à l'écran « Sécurité de mon compte ». */
    @Transactional(readOnly = true)
    public java.util.List<PasskeySummary> listCredentials(UUID authenticatedUserId) {
        return credentials.findAllByUserId(authenticatedUserId).stream()
                .map(c -> new PasskeySummary(c.getId(), c.getCreatedAt()))
                .toList();
    }

    /** Révoque une clé du compte connecté. Sans effet si elle appartient à un autre compte. */
    @Transactional
    public void deleteCredential(UUID authenticatedUserId, UUID credentialRowId) {
        credentials.findById(credentialRowId)
                .filter(c -> c.getUserId().equals(authenticatedUserId))
                .ifPresentOrElse(credentials::delete, () -> {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Clé introuvable");
                });
    }

    @Transactional
    public PasskeyOptionsResponse startLogin(String suppliedEmail) {
        String email = suppliedEmail.trim().toLowerCase();

        User user = users.findByEmail(email)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Identifiants invalides"));

        if (credentials.findAllByUserId(user.getId()).isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Aucune passkey enregistrée");
        }

        AssertionRequest assertion = relyingParty.startAssertion(
                StartAssertionOptions.builder()
                        .username(email)
                        .userVerification(UserVerificationRequirement.REQUIRED)
                        .timeout(challengeTtlSeconds * 1000L)
                        .build());

        UUID challengeId = UUID.randomUUID();

        challenges.save(new WebAuthnChallenge(
                challengeId,
                WebAuthnChallenge.Purpose.LOGIN,
                email,
                serializeOptions(assertion),
                null,
                null,
                null,
                null,
                Instant.now().plusSeconds(challengeTtlSeconds)
        ));

        try {
            return new PasskeyOptionsResponse(
                    challengeId,
                    assertion.toCredentialsGetJson()
            );
        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Impossible de générer les options de connexion");
        }
    }

    @Transactional
    public AuthResponse finishLogin(PasskeyVerifyRequest request) {
        WebAuthnChallenge challenge = challengeService.consume(
                request.challengeId(),
                WebAuthnChallenge.Purpose.LOGIN);

        try {
            AssertionRequest assertion =
                    AssertionRequest.fromJson(challenge.getOptionsJson());

            PublicKeyCredential<AuthenticatorAssertionResponse,
                    ClientAssertionExtensionOutputs> response =
                    PublicKeyCredential.parseAssertionResponseJson(
                            request.credentialJson());

            AssertionResult result = relyingParty.finishAssertion(
                    FinishAssertionOptions.builder()
                            .request(assertion)
                            .response(response)
                            .build());

            if (!result.isSuccess() || !result.isUserVerified()) {
                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Vérification de la passkey échouée");
            }

            User user = users.findByEmail(challenge.getEmail())
                    .filter(User::isEnabled)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.UNAUTHORIZED, "Compte indisponible"));

            credentials.findByCredentialId(
                    result.getCredentialId().getBase64Url())
                    .ifPresent(credential ->
                            credential.setSignatureCount(result.getSignatureCount()));

            return new AuthResponse(jwtService.generateToken(user));

        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            // La cause exacte (origine, RP ID, signature...) n'est jamais renvoyée au client,
            // mais sans elle un échec en production est impossible à diagnostiquer.
            log.warn("WebAuthn refusé : {}", e.toString());
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Connexion passkey refusée");
        }
    }
}
