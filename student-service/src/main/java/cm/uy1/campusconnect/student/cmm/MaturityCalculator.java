package cm.uy1.campusconnect.student.cmm;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Regle de notation du modele etage : on gravit les niveaux 2 a 5 tant que tous les
 * domaines cles du niveau sont satisfaits (score superieur ou egal au seuil).
 */
public final class MaturityCalculator {

    private MaturityCalculator() {
    }

    public static MaturityLevel levelOf(Map<KeyProcessArea, Integer> scores, int threshold) {
        MaturityLevel reached = MaturityLevel.INITIAL;
        for (MaturityLevel level : MaturityLevel.values()) {
            if (level == MaturityLevel.INITIAL) {
                continue;
            }
            boolean satisfied = KeyProcessArea.forLevel(level).stream()
                    .allMatch(kpa -> isSatisfied(scores.get(kpa), threshold));
            if (!satisfied) {
                break;
            }
            reached = level;
        }
        return reached;
    }

    public static boolean isSatisfied(Integer score, int threshold) {
        return score != null && score >= threshold;
    }

    /**
     * Part des domaines du niveau suivant deja satisfaits (0 a 100). 100 au niveau 5.
     */
    public static int progressToNextLevel(Map<KeyProcessArea, Integer> scores, MaturityLevel current, int threshold) {
        if (current == MaturityLevel.OPTIMIZING) {
            return 100;
        }
        List<KeyProcessArea> next = KeyProcessArea.forLevel(MaturityLevel.ofRank(current.rank() + 1));
        long done = next.stream().filter(k -> isSatisfied(scores.get(k), threshold)).count();
        return (int) Math.round(100.0 * done / next.size());
    }

    /**
     * Niveau global d'un etudiant : comme pour une organisation, il est borne par son
     * cours le moins mature (maillon faible).
     */
    public static MaturityLevel overall(Collection<MaturityLevel> perCourse) {
        return perCourse.stream()
                .min((a, b) -> Integer.compare(a.rank(), b.rank()))
                .orElse(MaturityLevel.INITIAL);
    }

    public static double average(Collection<MaturityLevel> perCourse) {
        return perCourse.stream().mapToInt(MaturityLevel::rank).average().orElse(1.0);
    }
}
