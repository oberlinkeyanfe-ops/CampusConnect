package cm.uy1.campusconnect.course.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import cm.uy1.campusconnect.course.domain.Grade;

public interface GradeRepository extends JpaRepository<Grade, UUID> {

    Optional<Grade> findByCourseIdAndStudentId(UUID courseId, UUID studentId);

    List<Grade> findByCourseId(UUID courseId);

    List<Grade> findByStudentId(UUID studentId);
}
