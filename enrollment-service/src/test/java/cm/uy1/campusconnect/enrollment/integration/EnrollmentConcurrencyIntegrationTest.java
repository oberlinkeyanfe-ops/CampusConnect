package cm.uy1.campusconnect.enrollment.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import cm.uy1.campusconnect.enrollment.client.CourseClient;
import cm.uy1.campusconnect.enrollment.client.CourseInfo;
import cm.uy1.campusconnect.enrollment.client.StudentClient;
import cm.uy1.campusconnect.enrollment.client.StudentProfile;
import cm.uy1.campusconnect.enrollment.domain.EnrollmentStatus;
import cm.uy1.campusconnect.enrollment.exception.ApiException;
import cm.uy1.campusconnect.enrollment.outbox.OutboxEventRepository;
import cm.uy1.campusconnect.enrollment.repository.CourseSeatsRepository;
import cm.uy1.campusconnect.enrollment.repository.EnrollmentRepository;
import cm.uy1.campusconnect.enrollment.security.CurrentUser;
import cm.uy1.campusconnect.enrollment.service.EnrollmentService;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.CreateEnrollmentRequest;
import cm.uy1.campusconnect.enrollment.web.dto.EnrollmentDtos.EnrollmentResponse;

/**
 * Service + vraie base PostgreSQL + vrai RabbitMQ. Les services distants sont simules.
 * Scenario de la soutenance : 50 etudiants s'inscrivent au meme instant a un cours de 10 places.
 * Ignore automatiquement si Docker n'est pas disponible.
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class EnrollmentConcurrencyIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("enrollment_db");

    @Container
    @ServiceConnection
    static final RabbitMQContainer RABBIT = new RabbitMQContainer("rabbitmq:3.13-management-alpine");

    static final String TEST_QUEUE = "test.enrollment-events";

    @MockBean
    private StudentClient studentClient;
    @MockBean
    private CourseClient courseClient;

    @Autowired
    private EnrollmentService service;
    @Autowired
    private EnrollmentRepository enrollments;
    @Autowired
    private CourseSeatsRepository seats;
    @Autowired
    private OutboxEventRepository outbox;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private AmqpAdmin amqpAdmin;
    @Autowired
    private TopicExchange campusEventsExchange;

    @Test
    void fiftySimultaneousStudentsNeverOverbookATenSeatCourse() throws Exception {
        // File d'ecoute qui joue le role du Course Service / Notification Service.
        // Pas d'auto-suppression : chaque receiveAndConvert(file, delai) ouvre puis annule un
        // consommateur, et RabbitMQ supprimerait la file des la premiere lecture.
        Queue queue = new Queue(TEST_QUEUE, false, false, false);
        amqpAdmin.declareQueue(queue);
        amqpAdmin.declareBinding(BindingBuilder.bind(queue).to(campusEventsExchange).with("enrollment.*"));

        UUID courseId = UUID.randomUUID();
        when(courseClient.get(eq(courseId), any())).thenReturn(new CourseInfo(courseId, "GL-DEVOPS", "DevOps", 10, "ACTIVE"));
        Map<String, UUID> students = new ConcurrentHashMap<>();
        when(studentClient.me(any())).thenAnswer(i -> {
            UUID userId = students.get((String) i.getArgument(0));
            return new StudentProfile(UUID.randomUUID(), userId, "26CC" + userId.toString().substring(0, 5),
                    "Etudiant", userId.toString().substring(0, 4), "e@uy1.cm", "ACTIVE");
        });

        int count = 50;
        ExecutorService pool = Executors.newFixedThreadPool(count);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            UUID userId = UUID.randomUUID();
            String token = "jeton-" + i;
            students.put(token, userId);
            Callable<String> enroll = () -> {
                start.await();
                try {
                    service.enroll(new CreateEnrollmentRequest(courseId, null),
                            new CurrentUser(userId, "STUDENT", "Etudiant"), token);
                    return "OK";
                } catch (ApiException e) {
                    return e.getCode();
                }
            };
            results.add(pool.submit(enroll));
        }
        start.countDown();
        List<String> outcomes = new ArrayList<>();
        for (Future<String> result : results) {
            outcomes.add(result.get());
        }
        pool.shutdown();

        assertThat(outcomes).filteredOn("OK"::equals).hasSize(10);
        assertThat(outcomes).filteredOn("COURSE_FULL"::equals).hasSize(40);
        assertThat(enrollments.countByCourseIdAndStatus(courseId, EnrollmentStatus.ACTIVE)).isEqualTo(10);
        assertThat(seats.findById(courseId).orElseThrow().getEnrolled()).isEqualTo(10);

        // Les 10 evenements enrollment.created sont publies (patron Outbox) et recus
        List<Object> received = new ArrayList<>();
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            Object message = rabbitTemplate.receiveAndConvert(TEST_QUEUE, 200);
            if (message != null) {
                received.add(message);
            }
            assertThat(received).hasSize(10);
        });
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(outbox.findAll()).allSatisfy(e -> assertThat(e.getPublishedAt()).isNotNull()));

        // Une annulation libere une place : un nouvel etudiant peut alors s'inscrire, puis plus personne
        String firstToken = students.entrySet().stream()
                .filter(e -> enrollments.findByStudentIdAndCourseId(e.getValue(), courseId).isPresent())
                .findFirst().orElseThrow().getKey();
        UUID firstStudent = students.get(firstToken);
        UUID firstEnrollment = enrollments.findByStudentIdAndCourseId(firstStudent, courseId).orElseThrow().getId();
        assertThat(service.cancel(firstEnrollment, new CurrentUser(firstStudent, "STUDENT", "x")).status())
                .isEqualTo(EnrollmentStatus.CANCELLED);
        assertThat(service.availability(courseId, "t").remaining()).isEqualTo(1);

        UUID latecomer = UUID.randomUUID();
        students.put("jeton-tard", latecomer);
        EnrollmentResponse late = service.enroll(new CreateEnrollmentRequest(courseId, null),
                new CurrentUser(latecomer, "STUDENT", "x"), "jeton-tard");
        assertThat(late.status()).isEqualTo(EnrollmentStatus.ACTIVE);

        UUID another = UUID.randomUUID();
        students.put("jeton-encore", another);
        assertThatThrownBy(() -> service.enroll(new CreateEnrollmentRequest(courseId, null),
                new CurrentUser(another, "STUDENT", "x"), "jeton-encore"))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("COURSE_FULL");

        // Reinscription de l'etudiant qui avait annule : refusee, le cours est de nouveau complet
        assertThatThrownBy(() -> service.enroll(new CreateEnrollmentRequest(courseId, null),
                new CurrentUser(firstStudent, "STUDENT", "x"), firstToken))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("COURSE_FULL");
        // Deja inscrit
        assertThatThrownBy(() -> service.enroll(new CreateEnrollmentRequest(courseId, null),
                new CurrentUser(latecomer, "STUDENT", "x"), "jeton-tard"))
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo("ALREADY_ENROLLED");
    }
}
