package cm.uy1.campusconnect.student.cmm;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CmmCourseRepository extends JpaRepository<CmmCourse, String> {

    List<CmmCourse> findAllByOrderByCodeAsc();
}
