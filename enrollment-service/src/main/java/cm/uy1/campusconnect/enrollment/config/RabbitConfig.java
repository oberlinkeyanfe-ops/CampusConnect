package cm.uy1.campusconnect.enrollment.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * L'Enrollment Service publie seulement : il declare l'exchange commun, chaque consommateur
 * (Course Service, Notification Service) declare et lie sa propre file.
 */
@Configuration
public class RabbitConfig {

    @Bean
    public TopicExchange campusEventsExchange(@Value("${messaging.exchange}") String exchange) {
        return new TopicExchange(exchange, true, false);
    }

    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
