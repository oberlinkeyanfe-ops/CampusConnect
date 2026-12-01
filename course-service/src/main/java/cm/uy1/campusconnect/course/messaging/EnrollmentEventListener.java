package cm.uy1.campusconnect.course.messaging;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import cm.uy1.campusconnect.course.config.MessagingProperties;
import cm.uy1.campusconnect.course.service.RosterService;

@Component
public class EnrollmentEventListener {

    private final RosterService rosterService;
    private final MessagingProperties messaging;

    public EnrollmentEventListener(RosterService rosterService, MessagingProperties messaging) {
        this.rosterService = rosterService;
        this.messaging = messaging;
    }

    @RabbitListener(queues = "${course.messaging.queue}")
    public void onEvent(EnrollmentEventMessage event, @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey) {
        if (event.courseId() == null || event.studentId() == null || event.enrollmentId() == null) {
            throw new AmqpRejectAndDontRequeueException("Evenement d'inscription incomplet : " + event);
        }
        if (messaging.routingKeys().enrollmentCreated().equals(routingKey)) {
            rosterService.onEnrollmentCreated(event);
        } else if (messaging.routingKeys().enrollmentCancelled().equals(routingKey)) {
            rosterService.onEnrollmentCancelled(event);
        }
    }
}
