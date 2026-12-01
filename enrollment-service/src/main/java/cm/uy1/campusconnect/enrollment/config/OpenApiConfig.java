package cm.uy1.campusconnect.enrollment.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/** Documentation interactive de l'API : /swagger-ui.html */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI enrollmentServiceApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("CampusConnect - Service Inscriptions")
                        .version("1.0.0")
                        .description("Inscription des etudiants aux cours, controle de la capacite et publication des evenements enrollment.created / enrollment.cancelled."))
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"));
    }
}
