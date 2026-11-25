package cm.uy1.campusconnect.student.cmm;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CmmAssessmentRepository extends JpaRepository<CmmAssessment, UUID> {

    List<CmmAssessment> findByStudentId(UUID studentId);

    List<CmmAssessment> findByStudentIdAndCourseCode(UUID studentId, String courseCode);
}
