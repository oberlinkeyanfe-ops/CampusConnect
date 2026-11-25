package cm.uy1.campusconnect.student.portfolio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ExperienceRepository extends JpaRepository<Experience, UUID> {

    List<Experience> findByStudentIdOrderByStartDateDesc(UUID studentId);

    Optional<Experience> findByIdAndStudentId(UUID id, UUID studentId);
}
