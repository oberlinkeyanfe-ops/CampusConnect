package cm.uy1.inf4057.discovery;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DiscoveryServerApplicationTests {

    @Test
    void leRegistreDemarre() {
        // Le contexte Eureka Server se charge sans erreur.
    }
}
