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
                .origins(Set.of(origin))
                .validateSignatureCounter(false)
                .build();
    }
}
