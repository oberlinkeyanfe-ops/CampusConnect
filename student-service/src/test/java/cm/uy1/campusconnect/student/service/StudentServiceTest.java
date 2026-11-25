package cm.uy1.campusconnect.student.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import cm.uy1.campusconnect.student.domain.Gender;
import cm.uy1.campusconnect.student.domain.Level;
import cm.uy1.campusconnect.student.domain.Student;
import cm.uy1.campusconnect.student.domain.StudentStatus;
import cm.uy1.campusconnect.student.exception.ApiException;
import cm.uy1.campusconnect.student.messaging.UserRegisteredMessage;
import cm.uy1.campusconnect.student.repository.StudentRepository;
import cm.uy1.campusconnect.student.web.dto.CreateStudentRequest;
import cm.uy1.campusconnect.student.web.dto.StudentResponse;
import cm.uy1.campusconnect.student.web.dto.UpdateMyProfileRequest;
import cm.uy1.campusconnect.student.web.dto.UpdateStudentRequest;

@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    @Mock
    private StudentRepository repository;
    @Mock
    private MatriculeGenerator matriculeGenerator;
    @InjectMocks
    private StudentService service;

    @Test
    void createAssignsMatriculeAndNormalizesEmail() {
        when(repository.existsByEmailIgnoreCase("awa@uy1.cm")).thenReturn(false);
        when(matriculeGenerator.next()).thenReturn("26CC00001");
        when(repository.save(any(Student.class))).thenAnswer(i -> i.getArgument(0));

        StudentResponse created = service.create(new CreateStudentRequest(null, " Awa ", "Ngono", " AWA@uy1.cm",
                "+237 690000000", LocalDate.of(2003, 5, 12), Gender.F, "Informatique", Level.M1));

        assertThat(created.matricule()).isEqualTo("26CC00001");
        assertThat(created.email()).isEqualTo("awa@uy1.cm");
        assertThat(created.firstName()).isEqualTo("Awa");
        assertThat(created.status()).isEqualTo(StudentStatus.ACTIVE);
        assertThat(created.level()).isEqualTo(Level.M1);
    }

    @Test
    void createRejectsDuplicateEmail() {
        when(repository.existsByEmailIgnoreCase("awa@uy1.cm")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateStudentRequest(null, "Awa", "Ngono", "awa@uy1.cm",
                null, null, null, null, Level.L1)))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(repository, never()).save(any());
    }

    @Test
    void registrationEventCreatesL1Profile() {
        UserRegisteredMessage message = message("STUDENT");
        when(repository.existsByUserId(message.userId())).thenReturn(false);
        when(repository.existsByEmailIgnoreCase("eric@uy1.cm")).thenReturn(false);
        when(matriculeGenerator.next()).thenReturn("26CC00002");
        when(repository.saveAndFlush(any(Student.class))).thenAnswer(i -> i.getArgument(0));

        Optional<StudentResponse> created = service.createFromRegistration(message);

        assertThat(created).hasValueSatisfying(s -> {
            assertThat(s.userId()).isEqualTo(message.userId());
            assertThat(s.level()).isEqualTo(Level.L1);
        });
    }

    @Test
    void redeliveredEventIsIgnored() {
        UserRegisteredMessage message = message("STUDENT");
        when(repository.existsByUserId(message.userId())).thenReturn(true);

        assertThat(service.createFromRegistration(message)).isEmpty();
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void registrationLinksExistingProfileCreatedByAdmin() {
        UserRegisteredMessage message = message("STUDENT");
        Student existing = new Student("26CC00003", "Eric", "Ndzi", "eric@uy1.cm", Level.L2);
        when(repository.existsByUserId(message.userId())).thenReturn(false);
        when(repository.existsByEmailIgnoreCase("eric@uy1.cm")).thenReturn(true);
        when(repository.findByEmailIgnoreCase("eric@uy1.cm")).thenReturn(Optional.of(existing));
        when(repository.save(existing)).thenReturn(existing);

        assertThat(service.createFromRegistration(message)).hasValueSatisfying(s -> {
            assertThat(s.userId()).isEqualTo(message.userId());
            assertThat(s.level()).isEqualTo(Level.L2);
        });
    }

    @Test
    void concurrentInsertIsTolerated() {
        UserRegisteredMessage message = message("STUDENT");
        when(repository.existsByUserId(message.userId())).thenReturn(false);
        when(repository.existsByEmailIgnoreCase("eric@uy1.cm")).thenReturn(false);
        when(matriculeGenerator.next()).thenReturn("26CC00004");
        when(repository.saveAndFlush(any(Student.class))).thenThrow(new DataIntegrityViolationException("dup"));

        assertThat(service.createFromRegistration(message)).isEmpty();
    }

    @Test
    void studentCannotReadSomeoneElsesProfile() {
        Student student = new Student("26CC00005", "A", "B", "a@uy1.cm", Level.L1);
        student.setUserId(UUID.randomUUID());
        when(repository.findById(student.getId())).thenReturn(Optional.of(student));

        assertThatThrownBy(() -> service.getForAccount(student.getId(), UUID.randomUUID()))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(service.getForAccount(student.getId(), student.getUserId()).id()).isEqualTo(student.getId());
    }

    @Test
    void updateChangesAcademicFields() {
        Student student = new Student("26CC00006", "A", "B", "a@uy1.cm", Level.L1);
        when(repository.findById(student.getId())).thenReturn(Optional.of(student));
        when(repository.save(student)).thenReturn(student);

        StudentResponse updated = service.update(student.getId(), new UpdateStudentRequest("Alice", "Bella",
                "690112233", LocalDate.of(2002, 1, 1), Gender.F, "Genie Logiciel", Level.M1, StudentStatus.SUSPENDED));

        assertThat(updated.firstName()).isEqualTo("Alice");
        assertThat(updated.program()).isEqualTo("Genie Logiciel");
        assertThat(updated.status()).isEqualTo(StudentStatus.SUSPENDED);
    }

    @Test
    void studentUpdatesOnlyContactFields() {
        UUID account = UUID.randomUUID();
        Student student = new Student("26CC00007", "A", "B", "a@uy1.cm", Level.L3);
        student.setUserId(account);
        when(repository.findByUserId(account)).thenReturn(Optional.of(student));
        when(repository.save(student)).thenReturn(student);

        StudentResponse updated = service.updateOwnProfile(account,
                new UpdateMyProfileRequest("677000000", LocalDate.of(2001, 2, 3), Gender.M));

        assertThat(updated.phone()).isEqualTo("677000000");
        assertThat(updated.level()).isEqualTo(Level.L3);
    }

    @Test
    void missingStudentIsNotFound() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(id)).isInstanceOf(ApiException.class).hasMessage("Etudiant introuvable");
        assertThatThrownBy(() -> service.delete(id)).isInstanceOf(ApiException.class);
    }

    @Test
    void statsFillMissingLevelsWithZero() {
        when(repository.count()).thenReturn(3L);
        when(repository.countByLevel()).thenReturn(List.of(levelCount(Level.L1, 2), levelCount(Level.M1, 1)));

        var stats = service.stats();

        assertThat(stats.total()).isEqualTo(3);
        assertThat(stats.byLevel()).containsEntry("L1", 2L).containsEntry("M1", 1L).containsEntry("L2", 0L);
    }

    private static StudentRepository.LevelCount levelCount(Level level, long total) {
        return new StudentRepository.LevelCount() {
            @Override
            public Level getLevel() {
                return level;
            }

            @Override
            public long getTotal() {
                return total;
            }
        };
    }

    private static UserRegisteredMessage message(String role) {
        return new UserRegisteredMessage(UUID.randomUUID(), "Eric@uy1.cm", "Eric", "Ndzi", role, Instant.now());
    }
}
