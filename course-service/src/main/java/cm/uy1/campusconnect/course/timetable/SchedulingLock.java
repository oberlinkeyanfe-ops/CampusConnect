package cm.uy1.campusconnect.course.timetable;

import org.springframework.stereotype.Component;

import cm.uy1.campusconnect.course.domain.Semester;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Sérialise la planification d'un même semestre.
 *
 * <p>Vérifier l'absence de conflit puis insérer la séance ne suffit pas : deux requêtes simultanées
 * peuvent chacune ne rien voir, puis réserver toutes deux la même salle. Un verrou consultatif
 * PostgreSQL, pris pour la durée de la transaction, garantit qu'une seule planification à la fois
 * examine et modifie l'emploi du temps d'un semestre. Il se libère seul à la fin de la transaction.
 */
@Component
public class SchedulingLock {

    /** Espace de clés propre à l'emploi du temps, pour ne pas croiser un autre verrou consultatif. */
    private static final long NAMESPACE = 0x54494D45_00000000L;

    @PersistenceContext
    private EntityManager entityManager;

    public void acquire(Semester semester) {
        entityManager.createNativeQuery("select pg_advisory_xact_lock(?1)")
                .setParameter(1, NAMESPACE + semester.ordinal())
                .getSingleResult();
    }
}
