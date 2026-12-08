package cm.uy1.campusconnect.student.admission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import cm.uy1.campusconnect.student.admission.AccountProvisioner.AdmissionAccepted;
import cm.uy1.campusconnect.student.config.MessagingProperties;

class AdmissionUnitTest {

    @Test
    void leNumeroDeDossierEstLisibleEtSonEmpreinteTolereLaSaisie() {
        String code = DossierCode.generate();

        assertThat(code).matches("[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}");
        assertThat(DossierCode.generate()).isNotEqualTo(code);
        assertThat(DossierCode.hash(code)).hasSize(64)
                .isEqualTo(DossierCode.hash(" " + code.toLowerCase().replace("-", " ") + " "));
        assertThat(DossierCode.hash(null)).isEqualTo(DossierCode.hash(""));
    }

    @Test
    void lAdresseInstitutionnelleReprendLePremierPrenom() {
        assertThat(InstitutionalEmail.allocate("Grâce Émilie", "Abéna", taken -> false))
                .isEqualTo("grace@campus-connect.com");
        assertThat(InstitutionalEmail.allocate("Jean-Paul", "Ndi", taken -> false))
                .isEqualTo("jean@campus-connect.com");
    }

    @Test
    void uneAdresseDejaPriseEstCompleteeParLeNomPuisUnNumero() {
        Set<String> used = Set.of("grace@campus-connect.com");
        assertThat(InstitutionalEmail.allocate("Grace", "Abena", used::contains))
                .isEqualTo("grace.abena@campus-connect.com");

        Set<String> crowded = Set.of("grace@campus-connect.com", "grace.abena@campus-connect.com",
                "grace.abena2@campus-connect.com");
        assertThat(InstitutionalEmail.allocate("Grace", "Abena", crowded::contains))
                .isEqualTo("grace.abena3@campus-connect.com");
    }

    @Test
    void unNomSansLettreLatineDonneUneAdresseValide() {
        assertThat(InstitutionalEmail.allocate("李", "王", taken -> false)).isEqualTo("etudiant@campus-connect.com");
        assertThat(InstitutionalEmail.allocate("李", "王", "etudiant@campus-connect.com"::equals))
                .isEqualTo("etudiant.etudiant@campus-connect.com");
    }

    @Test
    void lOuvertureDuCompteEstPublieeSurLEchangeCommun() {
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        MessagingProperties messaging = new MessagingProperties("campus.events",
                new MessagingProperties.RoutingKeys("user.registered", "admission.accepted"));
        AdmissionAccepted event = new AdmissionAccepted(UUID.randomUUID(), "grace@campus-connect.com", "Grace",
                "Abena", "26CC00001", "hash", Instant.now());

        new RabbitAccountProvisioner(rabbit, messaging).provision(event);

        verify(rabbit).convertAndSend("campus.events", "admission.accepted", event);
    }
}
