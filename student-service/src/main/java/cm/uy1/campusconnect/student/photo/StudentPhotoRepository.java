package cm.uy1.campusconnect.student.photo;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentPhotoRepository extends JpaRepository<StudentPhoto, UUID> {
}
