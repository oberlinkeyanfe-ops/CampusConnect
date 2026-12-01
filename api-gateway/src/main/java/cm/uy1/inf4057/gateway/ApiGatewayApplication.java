package cm.uy1.inf4057.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Point d'entree unique de la plateforme : toutes les requetes /api/** passent par ici.
 * Les routes sont declarees dans application.yml ; la validation du jeton reste faite
 * par chaque service, afin qu'un appel qui contournerait la Gateway soit refuse.
 */
@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
