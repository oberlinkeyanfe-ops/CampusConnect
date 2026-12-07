package cm.uy1.inf4057.auth.webauthn;

import cm.uy1.inf4057.auth.user.User;
import cm.uy1.inf4057.auth.user.UserRepository;
import com.yubico.webauthn.CredentialRepository;
import com.yubico.webauthn.RegisteredCredential;
import com.yubico.webauthn.data.AuthenticatorTransport;
import com.yubico.webauthn.data.ByteArray;
import com.yubico.webauthn.data.PublicKeyCredentialDescriptor;
import com.yubico.webauthn.data.PublicKeyCredentialType;
import com.yubico.webauthn.data.exception.Base64UrlException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@Transactional(readOnly = true)
public class JpaCredentialRepository implements CredentialRepository {

    private final PasskeyCredentialRepository credentialRepository;
    private final UserRepository userRepository;

    public JpaCredentialRepository(
            PasskeyCredentialRepository credentialRepository,
            UserRepository userRepository) {
        this.credentialRepository = credentialRepository;
        this.userRepository = userRepository;
    }

    @Override
    public Set<PublicKeyCredentialDescriptor> getCredentialIdsForUsername(
            String username) {
        Optional<User> user = userRepository.findByEmail(username);

        if (user.isEmpty()) {
            return Collections.emptySet();
        }

        return credentialRepository.findAllByUserId(user.get().getId())
                .stream()
                .map(credential -> PublicKeyCredentialDescriptor.builder()
                        .id(decode(credential.getCredentialId()))
                        .type(PublicKeyCredentialType.PUBLIC_KEY)
                        .transports(transportsOf(credential))
                        .build())
                .collect(Collectors.toSet());
    }

    @Override
    public Optional<ByteArray> getUserHandleForUsername(String username) {
        Optional<User> user = userRepository.findByEmail(username);

        if (user.isEmpty()) {
            return Optional.empty();
        }

        return credentialRepository.findAllByUserId(user.get().getId())
                .stream()
                .findFirst()
                .map(credential -> decode(credential.getUserHandle()));
    }

    @Override
    public Optional<String> getUsernameForUserHandle(ByteArray userHandle) {
        return credentialRepository.findFirstByUserHandle(
                        userHandle.getBase64Url())
                .flatMap(credential ->
                        userRepository.findById(credential.getUserId()))
                .map(User::getEmail);
    }

    @Override
    public Optional<RegisteredCredential> lookup(
            ByteArray credentialId,
            ByteArray userHandle) {
        return credentialRepository.findByCredentialIdAndUserHandle(
                        credentialId.getBase64Url(),
                        userHandle.getBase64Url())
                .map(this::toRegisteredCredential);
    }

    @Override
    public Set<RegisteredCredential> lookupAll(ByteArray credentialId) {
        return credentialRepository.findByCredentialId(
                        credentialId.getBase64Url())
                .map(credential -> Set.of(toRegisteredCredential(credential)))
                .orElseGet(Collections::emptySet);
    }

    private RegisteredCredential toRegisteredCredential(
            PasskeyCredential credential) {
        return RegisteredCredential.builder()
                .credentialId(decode(credential.getCredentialId()))
                .userHandle(decode(credential.getUserHandle()))
                .publicKeyCose(decode(credential.getPublicKeyCose()))
                .signatureCount(credential.getSignatureCount())
                .build();
    }

    private static Optional<Set<AuthenticatorTransport>> transportsOf(PasskeyCredential credential) {
        String stored = credential.getTransports();
        if (stored == null || stored.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(java.util.Arrays.stream(stored.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(AuthenticatorTransport::of)
                .collect(Collectors.toSet()));
    }

    private ByteArray decode(String value) {
        try {
            return ByteArray.fromBase64Url(value);
        } catch (Base64UrlException exception) {
            throw new IllegalStateException(
                    "Donnée WebAuthn Base64 URL invalide", exception);
        }
    }
}
