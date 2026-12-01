package cm.uy1.campusconnect.course.service;

import java.math.BigDecimal;

/** Grille des mentions sur 20, du systeme LMD camerounais. */
public enum GradeBand {

    A("Très bien", new BigDecimal("16")),
    B("Bien", new BigDecimal("14")),
    C("Assez bien", new BigDecimal("12")),
    D("Passable", new BigDecimal("10")),
    F("Ajourné", BigDecimal.ZERO);

    private final String mention;
    private final BigDecimal lowerBound;

    GradeBand(String mention, BigDecimal lowerBound) {
        this.mention = mention;
        this.lowerBound = lowerBound;
    }

    public String mention() {
        return mention;
    }

    public static GradeBand of(BigDecimal mark) {
        for (GradeBand band : values()) {
            if (mark.compareTo(band.lowerBound) >= 0) {
                return band;
            }
        }
        return F;
    }
}
