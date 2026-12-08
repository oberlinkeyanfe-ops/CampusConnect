package cm.uy1.campusconnect.student.admission;

import java.time.Clock;
import java.time.Instant;
import java.time.Year;
import java.util.UUID;

import org.springframework.amqp.AmqpException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cm.uy1.campusconnect.student.admission.AccountProvisioner.AdmissionAccepted;
import cm.uy1.campusconnect.student.admission.AdmissionDtos.AdmissionResponse;
import cm.uy1.campusconnect.student.admission.AdmissionDtos.ApplyRequest;
import cm.uy1.campusconnect.student.admission.AdmissionDtos.Receipt;
import cm.uy1.campusconnect.student.admission.AdmissionDtos.Tracking;
import cm.uy1.campusconnect.student.domain.Student;
import cm.uy1.campusconnect.student.exception.ApiException;
import cm.uy1.campusconnect.student.repository.StudentRepository;
import cm.uy1.campusconnect.student.service.MatriculeGenerator;

@Service
public class AdmissionService {

    private final AdmissionRepository admissions;
    private final StudentRepository students;
    private final MatriculeGenerator matricules;
    private final AccountProvisioner accounts;
    private final Clock clock;

    public AdmissionService(AdmissionRepository admissions, StudentRepository students, MatriculeGenerator matricules,
                            AccountProvisioner accounts, Clock clock) {
        this.admissions = admissions;
        this.students = students;
        this.matricules = matricules;
        this.accounts = accounts;
        this.clock = clock;
    }

    @Transactional
    public Receipt apply(ApplyRequest request) {
        if (request.graduationYear() > Year.now(clock).getValue()) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_GRADUATION_YEAR",
                    "L'année d'obtention du diplôme ne peut pas être dans le futur");
        }
        if (admissions.existsByPersonalEmailIgnoreCaseAndStatus(request.email().trim(), AdmissionStatus.PENDING)) {
            throw new ApiException(HttpStatus.CONFLICT, "ADMISSION_ALREADY_PENDING",
                    "Une demande est déjà en cours d'examen pour cette adresse");
        }
        String code = DossierCode.generate();
        Admission saved = admissions.save(new Admission(DossierCode.hash(code), request, Instant.now(clock)));
        return new Receipt(code, saved.getCreatedAt());
    }

    /** Numéro de dossier et adresse doivent correspondre : sinon, même réponse que pour un dossier inconnu. */
    @Transactional(readOnly = true)
    public Tracking track(String code, String email) {
        return admissions.findByCodeHash(DossierCode.hash(code))
                .filter(a -> a.getPersonalEmail().equalsIgnoreCase(email.trim()))
                .map(Tracking::from)
                .orElseThrow(AdmissionService::notFound);
    }

    @Transactional(readOnly = true)
    public Page<AdmissionResponse> list(AdmissionStatus status, Pageable pageable) {
        Page<Admission> page = status == null ? admissions.findAll(pageable) : admissions.findByStatus(status, pageable);
        return page.map(AdmissionResponse::from);
    }

    @Transactional(readOnly = true)
    public long pendingCount() {
        return admissions.countByStatus(AdmissionStatus.PENDING);
    }

    /**
     * Admission : le dossier étudiant, le matricule et l'adresse institutionnelle sont créés ici,
     * puis l'ouverture du compte est demandée au service d'authentification. Si le message ne part
     * pas, rien n'est enregistré et la scolarité peut recommencer.
     */
    @Transactional
    public AdmissionResponse accept(UUID id, UUID admin) {
        Admission admission = requirePending(id);
        String email = InstitutionalEmail.allocate(admission.getFirstName(), admission.getLastName(),
                students::existsByEmailIgnoreCase);

        Student student = new Student(matricules.next(), admission.getFirstName(), admission.getLastName(), email,
                admission.getLevel());
        student.setUserId(UUID.randomUUID());
        student.setPhone(admission.getPhone());
        student.setDateOfBirth(admission.getDateOfBirth());
        student.setGender(admission.getGender());
        student.setProgram(admission.getProgram());
        students.saveAndFlush(student);

        Instant now = Instant.now(clock);
        admission.accept(student, admin, now);
        admissions.saveAndFlush(admission);

        try {
            accounts.provision(new AdmissionAccepted(student.getUserId(), email, student.getFirstName(),
                    student.getLastName(), student.getMatricule(), admission.getCodeHash(), now));
        } catch (AmqpException brokerDown) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ACCOUNT_SERVICE_UNAVAILABLE",
                    "Le compte n'a pas pu être ouvert pour l'instant. Réessayez dans un moment.");
        }
        return AdmissionResponse.from(admission);
    }

    @Transactional
    public AdmissionResponse reject(UUID id, String reason, UUID admin) {
        Admission admission = requirePending(id);
        admission.reject(reason, admin, Instant.now(clock));
        return AdmissionResponse.from(admissions.save(admission));
    }

    private Admission requirePending(UUID id) {
        Admission admission = admissions.findById(id).orElseThrow(AdmissionService::notFound);
        if (!admission.isPending()) {
            throw new ApiException(HttpStatus.CONFLICT, "ADMISSION_ALREADY_DECIDED",
                    "Cette demande a déjà été traitée");
        }
        return admission;
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "ADMISSION_NOT_FOUND",
                "Aucune demande ne correspond à ce numéro de dossier et à cette adresse");
    }
}
