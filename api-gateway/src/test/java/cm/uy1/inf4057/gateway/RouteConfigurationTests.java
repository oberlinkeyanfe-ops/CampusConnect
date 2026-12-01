package cm.uy1.inf4057.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.RouteLocator;

import reactor.core.publisher.Flux;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "eureka.client.enabled=false",
                "AUTH_URI=http://localhost:8081",
                "STUDENT_URI=http://localhost:8082",
                "COURSE_URI=http://localhost:8085",
                "ENROLLMENT_URI=http://localhost:8086"
        })
class RouteConfigurationTests {

    @Autowired
    private RouteLocator routeLocator;

    @Test
    void lesQuatreServicesSontRoutes() {
        List<String> ids = Flux.from(routeLocator.getRoutes())
                .map(route -> route.getId())
                .collectList()
                .block();

        assertThat(ids).contains(
                "auth-service", "student-service", "course-service", "enrollment-service");
    }
}
