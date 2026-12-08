package cm.uy1.campusconnect.student.admission;

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;

/** Adresse attribuée à l'admission : prenom@, puis prenom.nom@, puis prenom.nom2@… */
public final class InstitutionalEmail {

    public static final String DOMAIN = "campus-connect.com";

    private InstitutionalEmail() {
    }

    public static String allocate(String firstName, String lastName, Predicate<String> taken) {
        String first = slug(firstWord(firstName));
        String last = slug(lastName);
        String candidate = address(first);
        if (!taken.test(candidate)) {
            return candidate;
        }
        String full = last.isEmpty() ? first : first + "." + last;
        candidate = address(full);
        for (int n = 2; taken.test(candidate); n++) {
            candidate = address(full + n);
        }
        return candidate;
    }

    private static String address(String local) {
        return local + "@" + DOMAIN;
    }

    private static String firstWord(String value) {
        return value.trim().split("[\\s-]+")[0];
    }

    static String slug(String value) {
        String ascii = Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String slug = ascii.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return slug.isEmpty() ? "etudiant" : slug;
    }
}
