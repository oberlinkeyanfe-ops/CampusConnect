package cm.uy1.campusconnect.student.cmm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class MaturityCalculatorTest {

    private static Map<KeyProcessArea, Integer> scoresUpTo(MaturityLevel level, int score) {
        Map<KeyProcessArea, Integer> scores = new EnumMap<>(KeyProcessArea.class);
        for (KeyProcessArea kpa : KeyProcessArea.values()) {
            if (kpa.level().rank() <= level.rank()) {
                scores.put(kpa, score);
            }
        }
        return scores;
    }

    @Test
    void noAssessmentMeansInitial() {
        assertThat(MaturityCalculator.levelOf(Map.of(), 60)).isEqualTo(MaturityLevel.INITIAL);
    }

    @Test
    void allLevelTwoAreasGiveManaged() {
        assertThat(MaturityCalculator.levelOf(scoresUpTo(MaturityLevel.MANAGED, 70), 60))
                .isEqualTo(MaturityLevel.MANAGED);
    }

    @Test
    void levelsAreStaged() {
        Map<KeyProcessArea, Integer> scores = scoresUpTo(MaturityLevel.OPTIMIZING, 90);
        scores.put(KeyProcessArea.DOCUMENTATION, 40);

        // Excellence aux niveaux 4 et 5 sans le niveau 3 : on reste au niveau 2
        assertThat(MaturityCalculator.levelOf(scores, 60)).isEqualTo(MaturityLevel.MANAGED);
    }

    @Test
    void thresholdIsInclusive() {
        assertThat(MaturityCalculator.levelOf(scoresUpTo(MaturityLevel.OPTIMIZING, 60), 60))
                .isEqualTo(MaturityLevel.OPTIMIZING);
        assertThat(MaturityCalculator.levelOf(scoresUpTo(MaturityLevel.OPTIMIZING, 59), 60))
                .isEqualTo(MaturityLevel.INITIAL);
    }

    @Test
    void progressCountsSatisfiedAreasOfNextLevel() {
        Map<KeyProcessArea, Integer> scores = scoresUpTo(MaturityLevel.MANAGED, 80);
        scores.put(KeyProcessArea.METHOD, 75);

        assertThat(MaturityCalculator.progressToNextLevel(scores, MaturityLevel.MANAGED, 60)).isEqualTo(50);
        assertThat(MaturityCalculator.progressToNextLevel(scores, MaturityLevel.OPTIMIZING, 60)).isEqualTo(100);
        assertThat(MaturityCalculator.progressToNextLevel(Map.of(), MaturityLevel.INITIAL, 60)).isZero();
    }

    @Test
    void overallIsBoundedByWeakestCourse() {
        List<MaturityLevel> levels = List.of(MaturityLevel.OPTIMIZING, MaturityLevel.DEFINED, MaturityLevel.MANAGED);
        assertThat(MaturityCalculator.overall(levels)).isEqualTo(MaturityLevel.MANAGED);
        assertThat(MaturityCalculator.average(levels)).isEqualTo(10.0 / 3);
        assertThat(MaturityCalculator.overall(List.of())).isEqualTo(MaturityLevel.INITIAL);
        assertThat(MaturityCalculator.average(List.of())).isEqualTo(1.0);
    }

    @Test
    void eachLevelAboveInitialHasKeyProcessAreas() {
        assertThat(KeyProcessArea.forLevel(MaturityLevel.INITIAL)).isEmpty();
        for (int rank = 2; rank <= 5; rank++) {
            assertThat(KeyProcessArea.forLevel(MaturityLevel.ofRank(rank))).isNotEmpty();
        }
        assertThatThrownBy(() -> MaturityLevel.ofRank(6)).isInstanceOf(IllegalArgumentException.class);
        assertThat(MaturityLevel.DEFINED.label()).isEqualTo("Défini");
        assertThat(MaturityLevel.DEFINED.description()).isNotBlank();
    }
}
