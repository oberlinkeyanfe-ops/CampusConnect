package cm.uy1.campusconnect.student.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/** Documentation interactive de l'API : /swagger-ui.html (contrat partage avec le reste de l'equipe). */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI studentServiceApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("CampusConnect - Service Etudiant")
                        .version("1.0.0")
                        .description("Profils etudiants, matricules, modele de maturite CMM par cours de Genie Logiciel et QR code."))
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"));
    }
}
