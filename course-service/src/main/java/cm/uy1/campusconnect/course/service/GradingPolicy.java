package cm.uy1.campusconnect.course.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import cm.uy1.campusconnect.course.config.CourseProperties;
import cm.uy1.campusconnect.course.domain.Grade;

/**
 * Regle de calcul de la note finale : moyenne ponderee (par defaut 30 % controle continu,
 * 20 % travaux pratiques, 50 % examen), arrondie au centieme. Un cours est valide a partir de 10/20.
 */
@Component
public class GradingPolicy {

    private static final BigDecimal TOLERANCE = new BigDecimal("0.001");

    private final BigDecimal continuousWeight;
    private final BigDecimal practicalWeight;
    private final BigDecimal examWeight;
    private final BigDecimal passMark;

    // Constructeur utilise par Spring ; l'autre sert aux tests unitaires.
    @Autowired
    public GradingPolicy(CourseProperties properties) {
        this(properties.grading());
    }

    GradingPolicy(CourseProperties.Grading grading) {
        this.continuousWeight = grading.continuousWeight();
        this.practicalWeight = grading.practicalWeight();
        this.examWeight = grading.examWeight();
        this.passMark = grading.passMark();
        BigDecimal sum = continuousWeight.add(practicalWeight).add(examWeight);
        if (sum.subtract(BigDecimal.ONE).abs().compareTo(TOLERANCE) > 0) {
            throw new IllegalStateException("La somme des ponderations doit valoir 1 (actuellement " + sum + ")");
        }
    }

    public BigDecimal finalMark(BigDecimal continuousAssessment, BigDecimal practicalWork, BigDecimal exam) {
        return continuousAssessment.multiply(continuousWeight)
                .add(practicalWork.multiply(practicalWeight))
                .add(exam.multiply(examWeight))
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal finalMark(Grade grade) {
        return finalMark(grade.getContinuousAssessment(), grade.getPracticalWork(), grade.getExam());
    }

    public boolean passed(BigDecimal finalMark) {
        return finalMark.compareTo(passMark) >= 0;
    }

    public BigDecimal passMark() {
        return passMark;
    }
}
