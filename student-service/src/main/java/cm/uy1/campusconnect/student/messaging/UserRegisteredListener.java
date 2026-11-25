package cm.uy1.campusconnect.student.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import cm.uy1.campusconnect.student.service.StudentService;

@Component
public class UserRegisteredListener {

    private static final Logger log = LoggerFactory.getLogger(UserRegisteredListener.class);

    private final StudentService studentService;

    public UserRegisteredListener(StudentService studentService) {
        this.studentService = studentService;
    }

    @RabbitListener(queues = "${student.messaging.queue}")
    public void onUserRegistered(UserRegisteredMessage message) {
        if (!message.isStudent()) {
            log.debug("Compte {} de role {} ignore", message.userId(), message.role());
            return;
        }
        studentService.createFromRegistration(message)
                .ifPresent(s -> log.info("Profil etudiant {} cree pour le compte {}", s.matricule(), message.userId()));
    }
}
