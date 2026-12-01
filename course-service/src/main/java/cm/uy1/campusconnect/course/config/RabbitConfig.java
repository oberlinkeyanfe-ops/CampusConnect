package cm.uy1.campusconnect.course.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * File dediee au Service Cours sur l'exchange commun : elle recoit les inscriptions et les
 * annulations publiees par l'Enrollment Service. Les messages en echec definitif partent en "dead letter".
 */
@Configuration
public class RabbitConfig {

    @Bean
    public TopicExchange campusEventsExchange(MessagingProperties messaging) {
        return new TopicExchange(messaging.exchange(), true, false);
    }

    @Bean
    public TopicExchange deadLetterExchange(MessagingProperties messaging) {
        return new TopicExchange(messaging.exchange() + ".dlx", true, false);
    }

    @Bean
    public Queue enrollmentEventsQueue(CourseProperties properties, MessagingProperties messaging) {
        return QueueBuilder.durable(properties.messaging().queue())
                .withArgument("x-dead-letter-exchange", messaging.exchange() + ".dlx")
                .withArgument("x-dead-letter-routing-key", properties.messaging().queue() + ".dlq")
                .build();
    }

    @Bean
    public Queue enrollmentEventsDeadLetterQueue(CourseProperties properties) {
        return QueueBuilder.durable(properties.messaging().queue() + ".dlq").build();
    }

    @Bean
    public Binding enrollmentCreatedBinding(Queue enrollmentEventsQueue, TopicExchange campusEventsExchange,
                                            MessagingProperties messaging) {
        return BindingBuilder.bind(enrollmentEventsQueue).to(campusEventsExchange)
                .with(messaging.routingKeys().enrollmentCreated());
    }

    @Bean
    public Binding enrollmentCancelledBinding(Queue enrollmentEventsQueue, TopicExchange campusEventsExchange,
                                              MessagingProperties messaging) {
        return BindingBuilder.bind(enrollmentEventsQueue).to(campusEventsExchange)
                .with(messaging.routingKeys().enrollmentCancelled());
    }

    @Bean
    public Binding enrollmentDeadLetterBinding(Queue enrollmentEventsDeadLetterQueue, TopicExchange deadLetterExchange,
                                               CourseProperties properties) {
        return BindingBuilder.bind(enrollmentEventsDeadLetterQueue).to(deadLetterExchange)
                .with(properties.messaging().queue() + ".dlq");
    }

    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory,
            MessageConverter converter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setMessageConverter(converter);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }
}
