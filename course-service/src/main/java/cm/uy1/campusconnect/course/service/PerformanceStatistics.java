package cm.uy1.campusconnect.course.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Indicateurs d'un cours calcules a partir des notes finales (null quand aucune note). */
public final class PerformanceStatistics {

    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    private PerformanceStatistics() {
    }

    public static BigDecimal average(List<BigDecimal> marks) {
        if (marks.isEmpty()) {
            return null;
        }
        BigDecimal sum = marks.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(marks.size()), 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal median(List<BigDecimal> marks) {
        if (marks.isEmpty()) {
            return null;
        }
        List<BigDecimal> sorted = marks.stream().sorted().toList();
        int middle = sorted.size() / 2;
        if (sorted.size() % 2 == 1) {
            return sorted.get(middle).setScale(2, RoundingMode.HALF_UP);
        }
        return sorted.get(middle - 1).add(sorted.get(middle)).divide(TWO, 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal min(List<BigDecimal> marks) {
        return marks.stream().min(Comparator.naturalOrder()).orElse(null);
    }

    public static BigDecimal max(List<BigDecimal> marks) {
        return marks.stream().max(Comparator.naturalOrder()).orElse(null);
    }

    /** Pourcentage (0 a 100) des notes superieures ou egales a la note de validation. */
    public static BigDecimal passRate(List<BigDecimal> marks, BigDecimal passMark) {
        if (marks.isEmpty()) {
            return null;
        }
        long passed = marks.stream().filter(m -> m.compareTo(passMark) >= 0).count();
        return BigDecimal.valueOf(passed * 100)
                .divide(BigDecimal.valueOf(marks.size()), 1, RoundingMode.HALF_UP);
    }

    /** Nombre d'etudiants par mention, toutes les mentions etant presentes (A a F). */
    public static Map<String, Long> distribution(List<BigDecimal> marks) {
        Map<GradeBand, Long> counts = new EnumMap<>(GradeBand.class);
        for (GradeBand band : GradeBand.values()) {
            counts.put(band, 0L);
        }
        marks.forEach(m -> counts.merge(GradeBand.of(m), 1L, Long::sum));
        Map<String, Long> result = new LinkedHashMap<>();
        counts.forEach((band, count) -> result.put(band.name(), count));
        return result;
    }
}
