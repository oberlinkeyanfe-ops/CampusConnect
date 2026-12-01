package cm.uy1.campusconnect.enrollment.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import cm.uy1.campusconnect.enrollment.domain.Enrollment;
import cm.uy1.campusconnect.enrollment.domain.EnrollmentStatus;

public interface EnrollmentRepository extends JpaRepository<Enrollment, UUID>, JpaSpecificationExecutor<Enrollment> {

    Optional<Enrollment> findByStudentIdAndCourseId(UUID studentId, UUID courseId);

    List<Enrollment> findByStudentIdOrderByEnrolledAtDesc(UUID studentId);

    long countByCourseIdAndStatus(UUID courseId, EnrollmentStatus status);

    /** Filtres combinables de la liste des inscriptions (null = pas de filtre). */
    static Specification<Enrollment> filter(UUID courseId, UUID studentId, EnrollmentStatus status) {
        return Specification.<Enrollment>where(equal("courseId", courseId))
                .and(equal("studentId", studentId))
                .and(equal("status", status));
    }

    private static Specification<Enrollment> equal(String attribute, Object value) {
        return value == null ? null : (root, query, cb) -> cb.equal(root.get(attribute), value);
    }
}
