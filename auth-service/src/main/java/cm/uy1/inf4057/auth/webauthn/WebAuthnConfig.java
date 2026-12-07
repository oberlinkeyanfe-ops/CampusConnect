package cm.uy1.inf4057.auth.webauthn;

import com.yubico.webauthn.RelyingParty;
import com.yubico.webauthn.data.RelyingPartyIdentity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Set;

@Configuration
public class WebAuthnConfig {

    @Bean
    public RelyingParty relyingParty(
            JpaCredentialRepository credentialRepository,
            @Value("${webauthn.rp-id:localhost}") String rpId,
            @Value("${webauthn.rp-name:CampusConnect}") String rpName,
            @Value("${webauthn.origin:http://localhost:3000}") String origin) {

        RelyingPartyIdentity identity = RelyingPartyIdentity.builder()
                .id(rpId)
                .name(rpName)
                .build();

        return RelyingParty.builder()
                .identity(identity)
                .credentialRepository(credentialRepository)
                // Plusieurs origines possibles, séparées par des virgules : le site hébergé
                // et http://localhost:3000 peuvent partager le même service en recette.
                .origins(java.util.Arrays.stream(origin.split(","))
                        .map(String::trim)
                        .filter(value -> !value.isEmpty())
                        .collect(java.util.stream.Collectors.toUnmodifiableSet()))
                .validateSignatureCounter(false)
                .build();
    }
}
