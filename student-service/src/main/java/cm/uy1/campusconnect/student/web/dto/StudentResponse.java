package cm.uy1.campusconnect.student.web.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import cm.uy1.campusconnect.student.domain.Gender;
import cm.uy1.campusconnect.student.domain.Level;
import cm.uy1.campusconnect.student.domain.Student;
import cm.uy1.campusconnect.student.domain.StudentStatus;

public record StudentResponse(
        UUID id,
        UUID userId,
        String matricule,
        String firstName,
        String lastName,
        String email,
        String phone,
        LocalDate dateOfBirth,
        Gender gender,
        String program,
        Level level,
        StudentStatus status,
        Instant createdAt,
        Instant updatedAt,
        Instant photoUpdatedAt) {

    public static StudentResponse from(Student s) {
        return new StudentResponse(s.getId(), s.getUserId(), s.getMatricule(), s.getFirstName(), s.getLastName(),
                s.getEmail(), s.getPhone(), s.getDateOfBirth(), s.getGender(), s.getProgram(), s.getLevel(),
                s.getStatus(), s.getCreatedAt(), s.getUpdatedAt(), s.getPhotoUpdatedAt());
    }
}
