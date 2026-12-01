package cm.uy1.campusconnect.enrollment.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.web.client.RestClientBuilderConfigurer;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;
import org.springframework.web.client.RestClient;

/**
 * Avec Eureka actif, le RestClient resout http://student-service et http://course-service via
 * le registre et repartit les appels entre les instances (Spring Cloud LoadBalancer).
 * Sans Eureka, le builder standard de Spring Boot est utilise avec des URL directes.
 */
@Configuration
public class HttpClientConfig {

    @Bean
    @LoadBalanced
    @Scope("prototype")
    @ConditionalOnProperty(name = "eureka.client.enabled", havingValue = "true")
    public RestClient.Builder loadBalancedRestClientBuilder(RestClientBuilderConfigurer configurer) {
        return configurer.configure(RestClient.builder());
    }
}
