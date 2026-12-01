package cm.uy1.campusconnect.course.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import cm.uy1.campusconnect.course.domain.Course;

public interface CourseRepository extends JpaRepository<Course, UUID>, JpaSpecificationExecutor<Course> {

    Optional<Course> findByCode(String code);

    boolean existsByCode(String code);

    List<Course> findByLecturerIdOrderByCodeAsc(UUID lecturerId);

    List<Course> findByIdIn(Collection<UUID> ids);
}
