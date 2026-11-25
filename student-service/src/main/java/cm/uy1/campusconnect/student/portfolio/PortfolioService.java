package cm.uy1.campusconnect.student.portfolio;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cm.uy1.campusconnect.student.domain.Student;
import cm.uy1.campusconnect.student.exception.ApiException;
import cm.uy1.campusconnect.student.portfolio.PortfolioDtos.ExperienceRequest;
import cm.uy1.campusconnect.student.portfolio.PortfolioDtos.ExperienceResponse;
import cm.uy1.campusconnect.student.portfolio.PortfolioDtos.PortfolioResponse;
import cm.uy1.campusconnect.student.portfolio.PortfolioDtos.PresentationRequest;
import cm.uy1.campusconnect.student.repository.StudentRepository;

@Service
public class PortfolioService {

    private final StudentRepository students;
    private final ExperienceRepository experiences;

    public PortfolioService(StudentRepository students, ExperienceRepository experiences) {
        this.students = students;
        this.experiences = experiences;
    }

    @Transactional(readOnly = true)
    public PortfolioResponse portfolio(UUID studentId) {
        return toResponse(students.findById(studentId).orElseThrow(ApiException::notFound));
    }

    private PortfolioResponse toResponse(Student student) {
        List<ExperienceResponse> items = experiences.findByStudentIdOrderByStartDateDesc(student.getId()).stream()
                .map(ExperienceResponse::from)
                .toList();
        return new PortfolioResponse(student.getHeadline(), student.getBio(), student.getSkills(), items);
    }

    @Transactional(readOnly = true)
    public PortfolioResponse publicPortfolio(UUID publicToken) {
        return toResponse(students.findByPublicToken(publicToken).orElseThrow(ApiException::notFound));
    }

    @Transactional
    public PortfolioResponse updatePresentation(UUID accountId, PresentationRequest request) {
        Student student = owner(accountId);
        List<String> skills = request.skills() == null ? List.of()
                : List.copyOf(new LinkedHashSet<>(request.skills().stream().map(String::trim).toList()));
        student.describe(blankToNull(request.headline()), blankToNull(request.bio()), skills);
        return toResponse(students.save(student));
    }

    @Transactional
    public ExperienceResponse addExperience(UUID accountId, ExperienceRequest request) {
        Experience experience = new Experience(owner(accountId).getId());
        apply(experience, request);
        return ExperienceResponse.from(experiences.save(experience));
    }

    @Transactional
    public ExperienceResponse updateExperience(UUID accountId, UUID experienceId, ExperienceRequest request) {
        Experience experience = ownedExperience(accountId, experienceId);
        apply(experience, request);
        return ExperienceResponse.from(experiences.save(experience));
    }

    @Transactional
    public void deleteExperience(UUID accountId, UUID experienceId) {
        experiences.delete(ownedExperience(accountId, experienceId));
    }

    private Student owner(UUID accountId) {
        return students.findByUserId(accountId).orElseThrow(ApiException::notFound);
    }

    private Experience ownedExperience(UUID accountId, UUID experienceId) {
        return experiences.findByIdAndStudentId(experienceId, owner(accountId).getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "EXPERIENCE_NOT_FOUND", "Experience introuvable"));
    }

    private static void apply(Experience experience, ExperienceRequest r) {
        experience.apply(r.type(), r.title().trim(), blankToNull(r.organization()), r.startDate(), r.endDate(),
                blankToNull(r.description()), blankToNull(r.link()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
