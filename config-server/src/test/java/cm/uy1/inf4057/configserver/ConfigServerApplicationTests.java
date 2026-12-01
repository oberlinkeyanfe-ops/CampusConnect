package cm.uy1.inf4057.configserver;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConfigServerApplicationTests {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void sertLaConfigurationDuServiceEtudiant() {
        String body = restTemplate.getForObject("/student-service/default", String.class);
        assertThat(body).contains("student-service");
        assertThat(body).contains("matricule-prefix");
    }

    @Test
    void sertLaConfigurationCommuneAUnServiceInconnu() {
        String body = restTemplate.getForObject("/service-inexistant/default", String.class);
        assertThat(body).contains("campus.events");
    }
}
