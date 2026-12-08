package cm.uy1.campusconnect.student.admission;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import cm.uy1.campusconnect.student.config.MessagingProperties;

@Component
public class RabbitAccountProvisioner implements AccountProvisioner {

    private final RabbitTemplate rabbit;
    private final MessagingProperties messaging;

    public RabbitAccountProvisioner(RabbitTemplate rabbit, MessagingProperties messaging) {
        this.rabbit = rabbit;
        this.messaging = messaging;
    }

    @Override
    public void provision(AdmissionAccepted event) {
        rabbit.convertAndSend(messaging.exchange(), messaging.routingKeys().admissionAccepted(), event);
    }
}
