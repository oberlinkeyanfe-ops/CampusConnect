package cm.uy1.inf4057.auth.webauthn;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;

/**
 * Régression : le navigateur transmet la réponse WebAuthn sous forme d'objet JSON.
 * Tant que le champ était typé {@code String}, toute vérification était rejetée en 400.
 */
class PasskeyVerifyRequestTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private static final String CHALLENGE = "5f0c1e0e-7f1e-4c58-9d4f-3a1f2b6c7d8e";

    @Test
    void accepteLaReponseSousFormeDObjet() throws Exception {
        String body = """
                {"challengeId":"%s","credential":{"id":"abc","type":"public-key","response":{"clientDataJSON":"e30"}}}
                """.formatted(CHALLENGE);

        PasskeyVerifyRequest request = mapper.readValue(body, PasskeyVerifyRequest.class);

        assertThat(mapper.readTree(request.credentialJson()).get("id").asText()).isEqualTo("abc");
        assertThat(request.credentialJson()).contains("\"clientDataJSON\":\"e30\"");
    }

    @Test
    void accepteLaReponseSousFormeDeChaine() throws Exception {
        String credential = "{\"id\":\"abc\",\"type\":\"public-key\"}";
        String body = mapper.writeValueAsString(
                java.util.Map.of("challengeId", CHALLENGE, "credential", credential));

        PasskeyVerifyRequest request = mapper.readValue(body, PasskeyVerifyRequest.class);

        assertThat(request.credentialJson()).isEqualTo(credential);
    }

    @Test
    void lesDeuxFormesProduisentLeMemeJson() throws Exception {
        String asObject = "{\"challengeId\":\"%s\",\"credential\":{\"id\":\"k1\"}}".formatted(CHALLENGE);
        String asString = "{\"challengeId\":\"%s\",\"credential\":\"{\\\"id\\\":\\\"k1\\\"}\"}".formatted(CHALLENGE);

        assertThat(mapper.readValue(asObject, PasskeyVerifyRequest.class).credentialJson())
                .isEqualTo(mapper.readValue(asString, PasskeyVerifyRequest.class).credentialJson());
    }
}
