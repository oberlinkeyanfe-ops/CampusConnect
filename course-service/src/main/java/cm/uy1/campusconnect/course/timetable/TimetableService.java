package cm.uy1.campusconnect.course.timetable;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cm.uy1.campusconnect.course.domain.Course;
import cm.uy1.campusconnect.course.domain.CourseStatus;
import cm.uy1.campusconnect.course.domain.Level;
import cm.uy1.campusconnect.course.domain.Semester;
import cm.uy1.campusconnect.course.exception.ApiException;
import cm.uy1.campusconnect.course.repository.CourseRepository;
import cm.uy1.campusconnect.course.timetable.TimetableDtos.CreateRoomRequest;
import cm.uy1.campusconnect.course.timetable.TimetableDtos.RoomResponse;
import cm.uy1.campusconnect.course.timetable.TimetableDtos.SessionRequest;
import cm.uy1.campusconnect.course.timetable.TimetableDtos.SessionResponse;
import cm.uy1.campusconnect.course.timetable.TimetableDtos.UpdateRoomRequest;

/**
 * Salles et emploi du temps.
 *
 * <p>Une séance n'est planifiée que si quatre conditions tiennent : la salle peut asseoir l'effectif
 * du cours, elle est libre sur le créneau, l'enseignant du cours n'enseigne pas ailleurs au même
 * moment, et la promotion (même filière, même niveau) n'a pas déjà cours.
 */
@Service
public class TimetableService {

    static final LocalTime DAY_START = LocalTime.of(7, 0);
    static final LocalTime DAY_END = LocalTime.of(20, 0);
    static final Duration MIN_DURATION = Duration.ofMinutes(30);

    private static final Comparator<ClassSession> WEEK_ORDER = Comparator
            .comparing(ClassSession::getDayOfWeek)
            .thenComparing(ClassSession::getStartTime)
            .thenComparing(session -> session.getCourse().getCode());

    private final RoomRepository rooms;
    private final ClassSessionRepository sessions;
    private final CourseRepository courses;
    private final SchedulingLock lock;
    private final Clock clock;

    public TimetableService(RoomRepository rooms, ClassSessionRepository sessions, CourseRepository courses,
                            SchedulingLock lock, Clock clock) {
        this.rooms = rooms;
        this.sessions = sessions;
        this.courses = courses;
        this.lock = lock;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- salles

    @Transactional(readOnly = true)
    public List<RoomResponse> listRooms() {
        return rooms.findAllByOrderByCodeAsc().stream().map(RoomResponse::from).toList();
    }

    @Transactional
    public RoomResponse createRoom(CreateRoomRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (rooms.existsByCode(code)) {
            throw roomCodeUsed(code);
        }
        Room room = new Room(code, request.name().trim(), trimToNull(request.building()), request.capacity(),
                request.type(), clock.instant());
        try {
            return RoomResponse.from(rooms.saveAndFlush(room));
        } catch (DataIntegrityViolationException e) {
            // Deux créations simultanées avec le même code : la contrainte d'unicité tranche
            throw roomCodeUsed(code);
        }
    }

    @Transactional
    public RoomResponse updateRoom(UUID id, UpdateRoomRequest request) {
        Room room = findRoom(id);
        room.describe(request.name().trim(), trimToNull(request.building()), request.capacity(), request.type(),
                request.active());
        return RoomResponse.from(room);
    }

    @Transactional
    public void deleteRoom(UUID id) {
        Room room = findRoom(id);
        if (sessions.existsByRoomId(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "ROOM_IN_USE",
                    "Des séances sont planifiées dans cette salle : désactivez-la plutôt que de la supprimer");
        }
        rooms.delete(room);
    }

    // --------------------------------------------------------------- séances

    @Transactional
    public SessionResponse schedule(UUID courseId, SessionRequest request) {
        Course course = courses.findById(courseId).orElseThrow(ApiException::courseNotFound);
        if (course.getStatus() == CourseStatus.ARCHIVED) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "COURSE_ARCHIVED",
                    "Un cours archivé ne peut plus être planifié");
        }
        Room room = validate(course, request, null);
        ClassSession session = new ClassSession(course, room, request.dayOfWeek(), request.startTime(),
                request.endTime(), request.type(), clock.instant());
        return SessionResponse.from(sessions.save(session));
    }

    @Transactional
    public SessionResponse reschedule(UUID sessionId, SessionRequest request) {
        ClassSession session = findSession(sessionId);
        Room room = validate(session.getCourse(), request, sessionId);
        session.reschedule(room, request.dayOfWeek(), request.startTime(), request.endTime(), request.type());
        return SessionResponse.from(session);
    }

    @Transactional
    public void cancel(UUID sessionId) {
        sessions.delete(findSession(sessionId));
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> forCourse(UUID courseId) {
        if (!courses.existsById(courseId)) {
            throw ApiException.courseNotFound();
        }
        return ordered(sessions.findForCourses(List.of(courseId)));
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> forCourses(Collection<UUID> courseIds) {
        return courseIds.isEmpty() ? List.of() : ordered(sessions.findForCourses(courseIds));
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> forLecturer(UUID lecturerId) {
        return ordered(sessions.search(null, null, null, lecturerId, null));
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> search(Semester semester, Level level, String program, UUID lecturerId, UUID roomId) {
        return ordered(sessions.search(semester, level, trimToNull(program), lecturerId, roomId));
    }

    /**
     * Refuse d'affecter à un cours un enseignant qui, sur les créneaux déjà planifiés de ce cours,
     * enseigne ailleurs. Appelé avant toute affectation.
     */
    @Transactional(readOnly = true)
    public void assertLecturerAvailable(UUID courseId, UUID lecturerId) {
        Course course = courses.findById(courseId).orElseThrow(ApiException::courseNotFound);
        for (ClassSession planned : sessions.findForCourses(List.of(courseId))) {
            sessions.overlappingForLecturer(lecturerId, planned.getDayOfWeek(), course.getSemester(),
                            planned.getStartTime(), planned.getEndTime(), null).stream()
                    .filter(other -> !other.getCourse().getId().equals(courseId))
                    .findFirst()
                    .ifPresent(other -> {
                        throw conflict("LECTURER_CONFLICT", "Cet enseignant assure déjà " + describe(other));
                    });
        }
    }

    // ------------------------------------------------------------- règles

    private Room validate(Course course, SessionRequest request, UUID excludedSession) {
        checkPeriod(request);

        // À partir d'ici, une seule planification à la fois examine ce semestre.
        lock.acquire(course.getSemester());

        Room room = findRoom(request.roomId());
        if (!room.isActive()) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "ROOM_INACTIVE",
                    "La salle " + room.getCode() + " n'est plus utilisable");
        }
        if (!room.seats(course.getCapacity())) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "ROOM_TOO_SMALL",
                    "La salle %s compte %d places pour un cours de %d étudiants"
                            .formatted(room.getCode(), room.getCapacity(), course.getCapacity()));
        }

        DayOfWeek day = request.dayOfWeek();
        LocalTime start = request.startTime();
        LocalTime end = request.endTime();
        Semester semester = course.getSemester();

        sessions.overlappingInRoom(room.getId(), day, semester, start, end, excludedSession).stream().findFirst()
                .ifPresent(other -> {
                    throw conflict("ROOM_CONFLICT", "La salle " + room.getCode() + " est occupée par " + describe(other));
                });

        if (course.getLecturerId() != null) {
            sessions.overlappingForLecturer(course.getLecturerId(), day, semester, start, end, excludedSession)
                    .stream().findFirst()
                    .ifPresent(other -> {
                        throw conflict("LECTURER_CONFLICT",
                                course.getLecturerName() + " assure déjà " + describe(other));
                    });
        }

        if (course.getProgram() != null) {
            sessions.overlappingForCohort(course.getProgram(), course.getLevel(), course.getId(), day, semester,
                            start, end, excludedSession).stream().findFirst()
                    .ifPresent(other -> {
                        throw conflict("COHORT_CONFLICT", "Les étudiants de %s %s ont déjà %s"
                                .formatted(course.getLevel(), course.getProgram(), describe(other)));
                    });
        }
        return room;
    }

    private static void checkPeriod(SessionRequest request) {
        if (request.dayOfWeek() == DayOfWeek.SUNDAY) {
            throw invalidPeriod("Aucun cours n'est planifié le dimanche");
        }
        if (!request.endTime().isAfter(request.startTime())) {
            throw invalidPeriod("L'heure de fin doit suivre l'heure de début");
        }
        if (request.startTime().isBefore(DAY_START) || request.endTime().isAfter(DAY_END)) {
            throw invalidPeriod("Les cours se tiennent entre 7 h et 20 h");
        }
        if (Duration.between(request.startTime(), request.endTime()).compareTo(MIN_DURATION) < 0) {
            throw invalidPeriod("Une séance dure au moins 30 minutes");
        }
    }

    private static String describe(ClassSession other) {
        return "%s le %s de %s à %s".formatted(other.getCourse().getCode(),
                other.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.FRENCH), other.getStartTime(),
                other.getEndTime());
    }

    private List<SessionResponse> ordered(List<ClassSession> found) {
        return found.stream().sorted(WEEK_ORDER).map(SessionResponse::from).toList();
    }

    private Room findRoom(UUID id) {
        return rooms.findById(id).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "ROOM_NOT_FOUND", "Salle introuvable"));
    }

    private ClassSession findSession(UUID id) {
        return sessions.findById(id).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "SESSION_NOT_FOUND", "Séance introuvable"));
    }

    private static ApiException roomCodeUsed(String code) {
        return new ApiException(HttpStatus.CONFLICT, "ROOM_CODE_ALREADY_USED", "Une salle existe déjà avec le code " + code);
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }

    private static ApiException invalidPeriod(String message) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_PERIOD", message);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
