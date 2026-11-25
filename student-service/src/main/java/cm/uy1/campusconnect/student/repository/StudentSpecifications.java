package cm.uy1.campusconnect.student.repository;

import org.springframework.data.jpa.domain.Specification;

import cm.uy1.campusconnect.student.domain.Level;
import cm.uy1.campusconnect.student.domain.Student;
import cm.uy1.campusconnect.student.domain.StudentStatus;

public final class StudentSpecifications {

    private StudentSpecifications() {
    }

    /** Recherche plein texte simple sur le nom, le prenom, l'email et le matricule. */
    public static Specification<Student> matches(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        String pattern = "%" + query.trim().toLowerCase() + "%";
        return (root, cq, cb) -> cb.or(
                cb.like(cb.lower(root.get("firstName")), pattern),
                cb.like(cb.lower(root.get("lastName")), pattern),
                cb.like(cb.lower(root.get("email")), pattern),
                cb.like(cb.lower(root.get("matricule")), pattern));
    }

    public static Specification<Student> hasLevel(Level level) {
        return level == null ? null : (root, cq, cb) -> cb.equal(root.get("level"), level);
    }

    public static Specification<Student> hasStatus(StudentStatus status) {
        return status == null ? null : (root, cq, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Student> inProgram(String program) {
        if (program == null || program.isBlank()) {
            return null;
        }
        return (root, cq, cb) -> cb.equal(cb.lower(root.get("program")), program.trim().toLowerCase());
    }
}
