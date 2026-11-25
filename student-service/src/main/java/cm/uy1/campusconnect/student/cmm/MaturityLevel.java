package cm.uy1.campusconnect.student.cmm;

/**
 * Les cinq niveaux du Capability Maturity Model (SEI), transposes a l'evaluation
 * des competences d'un etudiant dans un cours de Genie Logiciel.
 */
public enum MaturityLevel {

    INITIAL(1, "Initial", "Travail improvisé, résultats imprévisibles et dépendants de l'effort individuel"),
    MANAGED(2, "Géré", "Travail planifié et suivi, versionné, exigences maîtrisées"),
    DEFINED(3, "Défini", "Démarche méthodique et documentée, appliquée de façon cohérente"),
    QUANTITATIVELY_MANAGED(4, "Maîtrisé quantitativement", "Qualité mesurée et pilotée par des indicateurs"),
    OPTIMIZING(5, "En optimisation", "Amélioration continue, prévention des défauts, automatisation");

    private final int rank;
    private final String label;
    private final String description;

    MaturityLevel(int rank, String label, String description) {
        this.rank = rank;
        this.label = label;
        this.description = description;
    }

    public int rank() {
        return rank;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    public static MaturityLevel ofRank(int rank) {
        for (MaturityLevel level : values()) {
            if (level.rank == rank) {
                return level;
            }
        }
        throw new IllegalArgumentException("Niveau inexistant : " + rank);
    }
}
