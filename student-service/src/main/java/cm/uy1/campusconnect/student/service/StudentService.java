package cm.uy1.campusconnect.student.service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cm.uy1.campusconnect.student.domain.Level;
import cm.uy1.campusconnect.student.domain.Student;
import cm.uy1.campusconnect.student.domain.StudentStatus;
import cm.uy1.campusconnect.student.exception.ApiException;
import cm.uy1.campusconnect.student.messaging.UserRegisteredMessage;
import cm.uy1.campusconnect.student.repository.StudentRepository;
import cm.uy1.campusconnect.student.repository.StudentSpecifications;
import cm.uy1.campusconnect.student.web.dto.CreateStudentRequest;
import cm.uy1.campusconnect.student.web.dto.StudentResponse;
import cm.uy1.campusconnect.student.web.dto.StudentStatsResponse;
import cm.uy1.campusconnect.student.web.dto.UpdateMyProfileRequest;
import cm.uy1.campusconnect.student.web.dto.UpdateStudentRequest;

@Service
public class StudentService {

    private final StudentRepository repository;
    private final MatriculeGenerator matriculeGenerator;

    public StudentService(StudentRepository repository, MatriculeGenerator matriculeGenerator) {
        this.repository = repository;
        this.matriculeGenerator = matriculeGenerator;
    }

    @Transactional
    public StudentResponse create(CreateStudentRequest request) {
        String email = request.email().trim().toLowerCase();
        if (repository.existsByEmailIgnoreCase(email)) {
            throw ApiException.emailAlreadyUsed(email);
        }
        Student student = new Student(matriculeGenerator.next(), request.firstName().trim(),
                request.lastName().trim(), email, request.level());
        student.setUserId(request.userId());
        student.setPhone(request.phone());
        student.setDateOfBirth(request.dateOfBirth());
        student.setGender(request.gender());
        student.setProgram(request.program());
        return StudentResponse.from(repository.save(student));
    }

    /**
     * Creation automatique du profil a la reception de user.registered.
     * Idempotent : un message redelivre par RabbitMQ ne cree pas de doublon.
     */
    @Transactional
    public Optional<StudentResponse> createFromRegistration(UserRegisteredMessage message) {
        if (repository.existsByUserId(message.userId())) {
            return Optional.empty();
        }
        String email = message.email().trim().toLowerCase();
        if (repository.existsByEmailIgnoreCase(email)) {
            // Profil deja saisi par l'administration : on le rattache au compte nouvellement cree
            return repository.findByEmailIgnoreCase(email)
                    .filter(s -> s.getUserId() == null)
                    .map(s -> {
                        s.setUserId(message.userId());
                        return StudentResponse.from(repository.save(s));
                    });
        }
        Student student = new Student(matriculeGenerator.next(), message.firstName(), message.lastName(), email, Level.L1);
        student.setUserId(message.userId());
        try {
            return Optional.of(StudentResponse.from(repository.saveAndFlush(student)));
        } catch (DataIntegrityViolationException concurrentInsert) {
            return Optional.empty();
        }
    }

    @Transactional(readOnly = true)
    public StudentResponse get(UUID id) {
        return StudentResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public StudentResponse getForAccount(UUID id, UUID accountId) {
        Student student = find(id);
        if (!student.belongsTo(accountId)) {
            throw ApiException.forbidden();
        }
        return StudentResponse.from(student);
    }

    /**
     * Renvoie l'etudiant si l'appelant est membre du personnel ou proprietaire du profil.
     */
    @Transactional(readOnly = true)
    public Student requireAccess(UUID id, UUID accountId, boolean staff) {
        Student student = find(id);
        if (!staff && !student.belongsTo(accountId)) {
            throw ApiException.forbidden();
        }
        return student;
    }

    @Transactional(readOnly = true)
    public Student requireByUserId(UUID userId) {
        return repository.findByUserId(userId).orElseThrow(ApiException::notFound);
    }

    @Transactional(readOnly = true)
    public StudentResponse getByUserId(UUID userId) {
        return repository.findByUserId(userId).map(StudentResponse::from).orElseThrow(ApiException::notFound);
    }

    @Transactional(readOnly = true)
    public StudentResponse getByMatricule(String matricule) {
        return repository.findByMatricule(matricule.trim().toUpperCase())
                .map(StudentResponse::from)
                .orElseThrow(ApiException::notFound);
    }

    @Transactional(readOnly = true)
    public Page<StudentResponse> search(String query, Level level, String program, StudentStatus status, Pageable pageable) {
        Specification<Student> spec = Specification.where(StudentSpecifications.matches(query))
                .and(StudentSpecifications.hasLevel(level))
                .and(StudentSpecifications.inProgram(program))
                .and(StudentSpecifications.hasStatus(status));
        return repository.findAll(spec, pageable).map(StudentResponse::from);
    }

    @Transactional
    public StudentResponse update(UUID id, UpdateStudentRequest request) {
        Student student = find(id);
        student.setFirstName(request.firstName().trim());
        student.setLastName(request.lastName().trim());
        student.setPhone(request.phone());
        student.setDateOfBirth(request.dateOfBirth());
        student.setGender(request.gender());
        student.setProgram(request.program());
        student.setLevel(request.level());
        student.setStatus(request.status());
        return StudentResponse.from(repository.save(student));
    }

    @Transactional
    public StudentResponse updateOwnProfile(UUID accountId, UpdateMyProfileRequest request) {
        Student student = repository.findByUserId(accountId).orElseThrow(ApiException::notFound);
        student.setPhone(request.phone());
        student.setDateOfBirth(request.dateOfBirth());
        student.setGender(request.gender());
        return StudentResponse.from(repository.save(student));
    }

    @Transactional
    public void delete(UUID id) {
        repository.delete(find(id));
    }

    @Transactional(readOnly = true)
    public StudentStatsResponse stats() {
        Map<String, Long> byLevel = new LinkedHashMap<>();
        for (Level level : Level.values()) {
            byLevel.put(level.name(), 0L);
        }
        repository.countByLevel().forEach(c -> byLevel.put(c.getLevel().name(), c.getTotal()));
        return new StudentStatsResponse(repository.count(), byLevel);
    }

    private Student find(UUID id) {
        return repository.findById(id).orElseThrow(ApiException::notFound);
    }
}
