package cm.uy1.campusconnect.student.admission;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdmissionRepository extends JpaRepository<Admission, UUID> {

    Optional<Admission> findByCodeHash(String codeHash);

    boolean existsByPersonalEmailIgnoreCaseAndStatus(String personalEmail, AdmissionStatus status);

    Page<Admission> findByStatus(AdmissionStatus status, Pageable pageable);

    long countByStatus(AdmissionStatus status);
}
