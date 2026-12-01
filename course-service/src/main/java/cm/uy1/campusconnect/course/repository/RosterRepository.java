package cm.uy1.campusconnect.course.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import cm.uy1.campusconnect.course.domain.RosterEntry;

public interface RosterRepository extends JpaRepository<RosterEntry, UUID> {

    Optional<RosterEntry> findByCourseIdAndStudentId(UUID courseId, UUID studentId);

    List<RosterEntry> findByCourseIdAndActiveTrue(UUID courseId);

    List<RosterEntry> findByStudentIdAndActiveTrue(UUID studentId);

    boolean existsByCourseIdAndStudentIdAndActiveTrue(UUID courseId, UUID studentId);

    boolean existsByCourseIdAndActiveTrue(UUID courseId);
}
