package cm.uy1.campusconnect.student.service;

import java.time.Clock;
import java.time.Year;

import org.springframework.stereotype.Component;

import cm.uy1.campusconnect.student.config.StudentProperties;
import cm.uy1.campusconnect.student.repository.StudentRepository;

/**
 * Genere des matricules du type 26CC00042 : annee d'entree, code de l'etablissement, numero d'ordre.
 * Le numero provient d'une sequence PostgreSQL, ce qui garantit l'unicite meme avec plusieurs replicas.
 */
@Component
public class MatriculeGenerator {

    static final String CAMPUS_CODE = "CC";

    private final StudentRepository repository;
    private final StudentProperties properties;
    private final Clock clock;

    public MatriculeGenerator(StudentRepository repository, StudentProperties properties, Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
    }

    public String next() {
        return format(prefix(), repository.nextMatriculeSequence());
    }

    String prefix() {
        String configured = properties.matriculePrefix();
        if (configured != null && !configured.isBlank()) {
            return configured.trim();
        }
        return String.format("%02d", Year.now(clock).getValue() % 100);
    }

    static String format(String prefix, long sequence) {
        return String.format("%s%s%05d", prefix, CAMPUS_CODE, sequence);
    }
}
