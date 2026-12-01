package cm.uy1.campusconnect.enrollment.service;

import java.util.List;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cm.uy1.campusconnect.enrollment.client.CourseClient;
import cm.uy1.campusconnect.enrollment.client.CourseInfo;
import cm.uy1.campusconnect.enrollment.client.StudentClient;
import cm.uy1.campusconnect.enrollment.client.StudentProfile;
import cm.uy1.campusconnect.enrollment.domain.Enrollment;
import cm.uy1.campusconnect.enrollment.domain.EnrollmentStatus;
import cm.uy1.campusconnect.enrollment.exception.ApiException;
import cm.uy1.campusconnect.enrollment.repository.EnrollmentRepository;
import cm.uy1.campusconnect.enrollment.security.CurrentUser;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.AvailabilityResponse;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.CreateEnrollmentRequest;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.EnrollmentResponse;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.PageResponse;

/**
 * Inscription d'un etudiant a un cours : verification du dossier (Student Service),
 * du cours et de sa capacite (Course Service), puis reservation atomique de la place.
 */
@Service
public class EnrollmentService {

    private final StudentClient studentClient;
    private final CourseClient courseClient;
    private final EnrollmentWriter writer;
    private final EnrollmentRepository enrollments;

    public EnrollmentService(StudentClient studentClient, CourseClient courseClient, EnrollmentWriter writer,
                             EnrollmentRepository enrollments) {
        this.studentClient = studentClient;
        this.courseClient = courseClient;
        this.writer = writer;
        this.enrollments = enrollments;
    }

    public EnrollmentResponse enroll(CreateEnrollmentRequest request, CurrentUser user, String token) {
        UUID studentId = resolveStudent(request, user);
        StudentProfile student = user.isAdmin()
                ? studentClient.byUserId(studentId, token)
                : studentClient.me(token);
        if (!student.isActive()) {
            throw ApiException.studentNotActive(student.status());
        }
        CourseInfo course = courseClient.get(request.courseId(), token);
        if (!course.isOpen()) {
            throw ApiException.courseClosed(course.code());
        }
        try {
            return EnrollmentResponse.from(writer.enroll(studentId, student, course, user.id()));
        } catch (DataIntegrityViolationException e) {
            // Double clic : deux demandes simultanees du meme etudiant, la contrainte d'unicite tranche
            throw ApiException.alreadyEnrolled();
        }
    }

    public EnrollmentResponse cancel(UUID enrollmentId, CurrentUser user) {
        return EnrollmentResponse.from(writer.cancel(enrollmentId, user.id(), user.isAdmin()));
    }

    @Transactional(readOnly = true)
    public List<EnrollmentResponse> forStudent(UUID studentId, EnrollmentStatus status) {
        return enrollments.findByStudentIdOrderByEnrolledAtDesc(studentId).stream()
                .filter(e -> status == null || e.getStatus() == status)
                .map(EnrollmentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<EnrollmentResponse> search(UUID courseId, UUID studentId, EnrollmentStatus status,
                                                   Pageable pageable) {
        return PageResponse.of(enrollments.findAll(EnrollmentRepository.filter(courseId, studentId, status), pageable)
                .map(EnrollmentResponse::from));
    }

    @Transactional(readOnly = true)
    public EnrollmentResponse get(UUID id, CurrentUser user) {
        Enrollment enrollment = enrollments.findById(id).orElseThrow(ApiException::enrollmentNotFound);
        if (!user.isStaff() && !enrollment.belongsTo(user.id())) {
            throw ApiException.forbidden();
        }
        return EnrollmentResponse.from(enrollment);
    }

    /** Places restantes : capacite actuelle du Service Cours, inscrits comptes ici. */
    @Transactional(readOnly = true)
    public AvailabilityResponse availability(UUID courseId, String token) {
        CourseInfo course = courseClient.get(courseId, token);
        long enrolled = enrollments.countByCourseIdAndStatus(courseId, EnrollmentStatus.ACTIVE);
        long remaining = Math.max(0, course.capacity() - enrolled);
        return new AvailabilityResponse(courseId, course.code(), course.capacity(), enrolled, remaining, remaining == 0);
    }

    /** L'etudiant s'inscrit lui-meme ; la scolarite indique l'etudiant a inscrire. */
    static UUID resolveStudent(CreateEnrollmentRequest request, CurrentUser user) {
        if (user.isAdmin()) {
            if (request.studentId() == null) {
                throw ApiException.studentRequired();
            }
            return request.studentId();
        }
        if (request.studentId() != null && !request.studentId().equals(user.id())) {
            throw ApiException.forbidden();
        }
        return user.id();
    }
}
