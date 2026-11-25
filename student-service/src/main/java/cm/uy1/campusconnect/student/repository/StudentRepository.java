package cm.uy1.campusconnect.student.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import cm.uy1.campusconnect.student.domain.Student;

public interface StudentRepository extends JpaRepository<Student, UUID>, JpaSpecificationExecutor<Student> {

    Optional<Student> findByUserId(UUID userId);

    List<Student> findByUserIdIsNotNull(Pageable pageable);

    Optional<Student> findByMatricule(String matricule);

    Optional<Student> findByPublicToken(UUID publicToken);

    Optional<Student> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByUserId(UUID userId);

    @Query(value = "select nextval('student_matricule_seq')", nativeQuery = true)
    long nextMatriculeSequence();

    @Query("select s.level as level, count(s) as total from Student s group by s.level order by s.level")
    List<LevelCount> countByLevel();

    interface LevelCount {
        cm.uy1.campusconnect.student.domain.Level getLevel();

        long getTotal();
    }
}
