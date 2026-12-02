package cm.uy1.inf4057.gateway;

import java.time.Instant;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reponse renvoyee quand le disjoncteur s'ouvre : un service indisponible ne doit pas
 * faire remonter une erreur technique au navigateur.
 */
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    // Toutes les methodes : un POST dont la route est coupee doit recevoir 503, pas 405.
    @RequestMapping("/{service}")
    public ResponseEntity<Map<String, Object>> fallback(@PathVariable String service) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of(
                        "status", 503,
                        "service", service,
                        "message", "Le service est momentanement indisponible. Reessayez dans un instant.",
                        "timestamp", Instant.now().toString()));
    }
}
