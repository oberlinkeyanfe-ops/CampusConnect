package cm.uy1.campusconnect.student.demo;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

/**
 * Emet des jetons au format exact de l'Auth Service (HS256, claims sub, role, email, name).
 * N'existe que dans le profil demo : en integration, seuls les jetons de l'Auth Service sont acceptes.
 */
@Component
@Profile("demo")
public class DemoTokenIssuer {

    static final Duration VALIDITY = Duration.ofHours(8);

    private final JwtEncoder encoder;
    private final String issuer;
    private final Clock clock;

    public DemoTokenIssuer(@Value("${security.jwt.secret}") String secret,
                           @Value("${security.jwt.issuer:campusconnect-auth}") String issuer,
                           Clock clock) {
        SecretKeySpec key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        this.issuer = issuer;
        this.clock = clock;
    }

    public String issue(DemoAccount account) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(account.userId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(VALIDITY))
                .claim("role", account.role())
                .claim("email", account.email())
                .claim("name", account.displayName())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
