package cm.uy1.campusconnect.student.cmm;

import java.util.Arrays;
import java.util.List;

/**
 * Domaines cles (Key Process Areas) a satisfaire pour atteindre chaque niveau.
 * Comme dans le CMM "etage", un niveau n'est acquis que si tous ses domaines et ceux
 * des niveaux inferieurs sont satisfaits.
 */
public enum KeyProcessArea {

    PLANNING(MaturityLevel.MANAGED, "Planification et suivi",
            "Planifie ses tâches, respecte les jalons et rend compte de l'avancement"),
    CONFIGURATION(MaturityLevel.MANAGED, "Gestion de configuration",
            "Versionne son travail (Git), gère les branches et les livraisons"),
    REQUIREMENTS(MaturityLevel.MANAGED, "Gestion des exigences",
            "Comprend, reformule et trace les besoins à satisfaire"),

    METHOD(MaturityLevel.DEFINED, "Démarche définie",
            "Applique une méthode reconnue (UML, DDD, architecture en couches) de manière cohérente"),
    DOCUMENTATION(MaturityLevel.DEFINED, "Documentation et revues",
            "Produit une documentation exploitable et participe aux revues de code"),

    MEASUREMENT(MaturityLevel.QUANTITATIVELY_MANAGED, "Mesure de la qualité",
            "Mesure la couverture de tests, les défauts et les performances"),
    QUALITY_CONTROL(MaturityLevel.QUANTITATIVELY_MANAGED, "Pilotage par indicateurs",
            "Fixe des objectifs chiffrés et corrige les écarts constatés"),

    DEFECT_PREVENTION(MaturityLevel.OPTIMIZING, "Prévention des défauts",
            "Automatise les contrôles (CI/CD) et analyse les causes des anomalies"),
    CONTINUOUS_IMPROVEMENT(MaturityLevel.OPTIMIZING, "Amélioration continue",
            "Refactorise, assure une veille technologique et propose des innovations");

    private final MaturityLevel level;
    private final String title;
    private final String description;

    KeyProcessArea(MaturityLevel level, String title, String description) {
        this.level = level;
        this.title = title;
        this.description = description;
    }

    public MaturityLevel level() {
        return level;
    }

    public String title() {
        return title;
    }

    public String description() {
        return description;
    }

    public static List<KeyProcessArea> forLevel(MaturityLevel level) {
        return Arrays.stream(values()).filter(k -> k.level == level).toList();
    }
}
