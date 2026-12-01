package cm.uy1.campusconnect.course.repository;

import java.util.Locale;
import java.util.UUID;

import org.springframework.data.jpa.domain.Specification;

import cm.uy1.campusconnect.course.domain.Course;
import cm.uy1.campusconnect.course.domain.CourseStatus;
import cm.uy1.campusconnect.course.domain.Level;
import cm.uy1.campusconnect.course.domain.Semester;

/** Filtres combinables de la recherche dans le catalogue. */
public final class CourseSpecifications {

    private CourseSpecifications() {
    }

    public static Specification<Course> search(String q, Level level, Semester semester, UUID lecturerId,
                                               CourseStatus status) {
        return Specification.where(text(q))
                .and(equal("level", level))
                .and(equal("semester", semester))
                .and(equal("lecturerId", lecturerId))
                .and(equal("status", status));
    }

    /** Recherche sur le code, l'intitule ou le nom de l'enseignant. */
    static Specification<Course> text(String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        String pattern = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("code")), pattern),
                cb.like(cb.lower(root.get("title")), pattern),
                cb.like(cb.lower(cb.coalesce(root.get("lecturerName"), "")), pattern));
    }

    static Specification<Course> equal(String attribute, Object value) {
        return value == null ? null : (root, query, cb) -> cb.equal(root.get(attribute), value);
    }
}
