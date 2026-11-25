package cm.uy1.campusconnect.student.portfolio;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import cm.uy1.campusconnect.student.portfolio.PortfolioDtos.ExperienceRequest;
import cm.uy1.campusconnect.student.portfolio.PortfolioDtos.ExperienceResponse;
import cm.uy1.campusconnect.student.portfolio.PortfolioDtos.PortfolioResponse;
import cm.uy1.campusconnect.student.portfolio.PortfolioDtos.PresentationRequest;
import cm.uy1.campusconnect.student.service.StudentService;
import jakarta.validation.Valid;

/**
 * Profil enrichi : l'etudiant redige lui-meme sa presentation, ses competences et son parcours.
 * Le personnel le consulte ; la version publique est ouverte par le QR code.
 */
@RestController
@RequestMapping("/api/students")
public class PortfolioController {

    private final PortfolioService portfolioService;
    private final StudentService studentService;

    public PortfolioController(PortfolioService portfolioService, StudentService studentService) {
        this.portfolioService = portfolioService;
        this.studentService = studentService;
    }

    @GetMapping("/me/portfolio")
    @PreAuthorize("hasRole('STUDENT')")
    public PortfolioResponse mine(@AuthenticationPrincipal Jwt jwt) {
        return portfolioService.portfolio(studentService.requireByUserId(account(jwt)).getId());
    }

    @PutMapping("/me/portfolio")
    @PreAuthorize("hasRole('STUDENT')")
    public PortfolioResponse updatePresentation(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PresentationRequest request) {
        return portfolioService.updatePresentation(account(jwt), request);
    }

    @PostMapping("/me/experiences")
    @PreAuthorize("hasRole('STUDENT')")
    @ResponseStatus(HttpStatus.CREATED)
    public ExperienceResponse addExperience(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ExperienceRequest request) {
        return portfolioService.addExperience(account(jwt), request);
    }

    @PutMapping("/me/experiences/{experienceId}")
    @PreAuthorize("hasRole('STUDENT')")
    public ExperienceResponse updateExperience(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID experienceId,
                                               @Valid @RequestBody ExperienceRequest request) {
        return portfolioService.updateExperience(account(jwt), experienceId, request);
    }

    @DeleteMapping("/me/experiences/{experienceId}")
    @PreAuthorize("hasRole('STUDENT')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteExperience(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID experienceId) {
        portfolioService.deleteExperience(account(jwt), experienceId);
    }

    @GetMapping("/{id}/portfolio")
    public PortfolioResponse portfolio(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        String role = jwt.getClaimAsString("role");
        boolean staff = "ADMIN".equals(role) || "LECTURER".equals(role);
        return portfolioService.portfolio(studentService.requireAccess(id, account(jwt), staff).getId());
    }

    @GetMapping("/public/portfolio/{token}")
    public PortfolioResponse publicPortfolio(@PathVariable UUID token) {
        return portfolioService.publicPortfolio(token);
    }

    private static UUID account(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
