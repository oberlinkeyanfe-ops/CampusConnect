package cm.uy1.inf4057.auth.account;

import cm.uy1.inf4057.auth.user.AccountService;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

/** Ouvre le compte d'un étudiant quand le service étudiant annonce son admission. */
@Component
public class AdmissionAcceptedListener {

    static final String QUEUE = "auth.admission-accepted";

    private static final Logger log = LoggerFactory.getLogger(AdmissionAcceptedListener.class);

    private final AccountService accounts;

    public AdmissionAcceptedListener(AccountService accounts) {
        this.accounts = accounts;
    }

    /** Idempotent : un message redélivré ne crée pas de second compte. */
    @RabbitListener(queues = QUEUE)
    public void onAdmissionAccepted(AdmissionAccepted event) {
        boolean created = accounts.provisionStudent(event.userId(), event.email(), event.firstName(),
                event.lastName(), event.matricule(), event.activationHash());
        if (created) {
            log.info("Compte ouvert pour l'étudiant {}", event.matricule());
        } else {
            log.warn("Admission {} ignorée : compte ou adresse déjà existants", event.matricule());
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AdmissionAccepted(UUID userId, String email, String firstName, String lastName,
                                    String matricule, String activationHash) {
    }

    @Configuration
    static class Topology {

        @Bean
        TopicExchange campusEventsExchange() {
            return new TopicExchange("campus.events", true, false);
        }

        @Bean
        Queue admissionAcceptedQueue() {
            return QueueBuilder.durable(QUEUE).build();
        }

        @Bean
        Binding admissionAcceptedBinding(Queue admissionAcceptedQueue, TopicExchange campusEventsExchange) {
            return BindingBuilder.bind(admissionAcceptedQueue).to(campusEventsExchange).with("admission.accepted");
        }
    }
}
