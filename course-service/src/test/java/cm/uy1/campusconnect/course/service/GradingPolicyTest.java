package cm.uy1.campusconnect.course.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import cm.uy1.campusconnect.course.config.CourseProperties;

class GradingPolicyTest {

    static final GradingPolicy POLICY = new GradingPolicy(new CourseProperties.Grading(
            new BigDecimal("0.3"), new BigDecimal("0.2"), new BigDecimal("0.5"), BigDecimal.TEN));

    @Test
    void finalMarkIsWeightedAverageRoundedToHundredth() {
        // 0.3 x 12 + 0.2 x 15 + 0.5 x 9 = 3.6 + 3 + 4.5 = 11.10
        assertThat(POLICY.finalMark(new BigDecimal("12"), new BigDecimal("15"), new BigDecimal("9")))
                .isEqualByComparingTo("11.10");
        // 0.3 x 13.33 + 0.2 x 0 + 0.5 x 10.01 = 3.999 + 5.005 = 9.004 -> 9.00
        assertThat(POLICY.finalMark(new BigDecimal("13.33"), BigDecimal.ZERO, new BigDecimal("10.01")))
                .isEqualByComparingTo("9.00");
    }

    @Test
    void passMarkIsInclusive() {
        assertThat(POLICY.passed(new BigDecimal("10.00"))).isTrue();
        assertThat(POLICY.passed(new BigDecimal("9.99"))).isFalse();
        assertThat(POLICY.passMark()).isEqualByComparingTo("10");
    }

    @Test
    void weightsMustSumToOne() {
        assertThatThrownBy(() -> new GradingPolicy(new CourseProperties(null, new CourseProperties.Grading(
                new BigDecimal("0.5"), new BigDecimal("0.5"), new BigDecimal("0.5"), BigDecimal.TEN))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("1.5");
    }

    @ParameterizedTest
    @CsvSource({"20,A,Très bien", "16,A,Très bien", "15.99,B,Bien", "14,B,Bien", "12.5,C,Assez bien",
            "10,D,Passable", "9.99,F,Ajourné", "0,F,Ajourné"})
    void bandsFollowLmdScale(String mark, String band, String mention) {
        GradeBand result = GradeBand.of(new BigDecimal(mark));
        assertThat(result.name()).isEqualTo(band);
        assertThat(result.mention()).isEqualTo(mention);
    }

    @Test
    void statisticsOnEvenAndOddSamples() {
        List<BigDecimal> marks = List.of(new BigDecimal("8"), new BigDecimal("12"), new BigDecimal("15"),
                new BigDecimal("17"));
        assertThat(PerformanceStatistics.average(marks)).isEqualByComparingTo("13.00");
        assertThat(PerformanceStatistics.median(marks)).isEqualByComparingTo("13.50");
        assertThat(PerformanceStatistics.median(marks.subList(0, 3))).isEqualByComparingTo("12.00");
        assertThat(PerformanceStatistics.min(marks)).isEqualByComparingTo("8");
        assertThat(PerformanceStatistics.max(marks)).isEqualByComparingTo("17");
        assertThat(PerformanceStatistics.passRate(marks, BigDecimal.TEN)).isEqualByComparingTo("75.0");
        assertThat(PerformanceStatistics.distribution(marks))
                .containsExactly(java.util.Map.entry("A", 1L), java.util.Map.entry("B", 1L),
                        java.util.Map.entry("C", 1L), java.util.Map.entry("D", 0L), java.util.Map.entry("F", 1L));
    }

    @Test
    void statisticsAreNullWithoutMarks() {
        List<BigDecimal> none = List.of();
        assertThat(PerformanceStatistics.average(none)).isNull();
        assertThat(PerformanceStatistics.median(none)).isNull();
        assertThat(PerformanceStatistics.min(none)).isNull();
        assertThat(PerformanceStatistics.max(none)).isNull();
        assertThat(PerformanceStatistics.passRate(none, BigDecimal.TEN)).isNull();
        assertThat(PerformanceStatistics.distribution(none)).containsValues(0L).hasSize(5);
    }
}
