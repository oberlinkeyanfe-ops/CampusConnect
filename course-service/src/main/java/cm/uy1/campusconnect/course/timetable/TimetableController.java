package cm.uy1.campusconnect.course.timetable;

import java.util.List;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import cm.uy1.campusconnect.course.domain.Level;
import cm.uy1.campusconnect.course.domain.Semester;
import cm.uy1.campusconnect.course.timetable.TimetableDtos.CreateRoomRequest;
import cm.uy1.campusconnect.course.timetable.TimetableDtos.RoomResponse;
import cm.uy1.campusconnect.course.timetable.TimetableDtos.SessionRequest;
import cm.uy1.campusconnect.course.timetable.TimetableDtos.SessionResponse;
import cm.uy1.campusconnect.course.timetable.TimetableDtos.UpdateRoomRequest;
import jakarta.validation.Valid;

/**
 * Salles et emploi du temps. Tout utilisateur connecté consulte ; seule la scolarité planifie.
 *
 * <p>Les routes restent sous {@code /api/courses} : la Gateway et le frontend les atteignent
 * sans nouvelle règle de routage.
 */
@RestController
@RequestMapping("/api/courses")
public class TimetableController {

    private final TimetableService timetable;

    public TimetableController(TimetableService timetable) {
        this.timetable = timetable;
    }

    @GetMapping("/rooms")
    public List<RoomResponse> rooms() {
        return timetable.listRooms();
    }

    @PostMapping("/rooms")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public RoomResponse createRoom(@Valid @RequestBody CreateRoomRequest request) {
        return timetable.createRoom(request);
    }

    @PutMapping("/rooms/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public RoomResponse updateRoom(@PathVariable UUID id, @Valid @RequestBody UpdateRoomRequest request) {
        return timetable.updateRoom(id, request);
    }

    @DeleteMapping("/rooms/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRoom(@PathVariable UUID id) {
        timetable.deleteRoom(id);
    }

    /**
     * Emploi du temps filtré : par promotion (semestre, niveau, filière), par enseignant, par salle,
     * ou pour une liste de cours — celle des inscriptions d'un étudiant, par exemple.
     */
    @GetMapping("/timetable")
    public List<SessionResponse> timetable(@RequestParam(required = false) Semester semester,
                                           @RequestParam(required = false) Level level,
                                           @RequestParam(required = false) String program,
                                           @RequestParam(required = false) UUID lecturerId,
                                           @RequestParam(required = false) UUID roomId,
                                           @RequestParam(required = false) List<UUID> courseIds) {
        if (courseIds != null) {
            return timetable.forCourses(courseIds);
        }
        return timetable.search(semester, level, program, lecturerId, roomId);
    }

    /** Séances des cours dont l'enseignant connecté a la charge. */
    @GetMapping("/timetable/mine")
    @PreAuthorize("hasRole('LECTURER')")
    public List<SessionResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return timetable.forLecturer(UUID.fromString(jwt.getSubject()));
    }

    @GetMapping("/{courseId}/sessions")
    public List<SessionResponse> sessions(@PathVariable UUID courseId) {
        return timetable.forCourse(courseId);
    }

    @PostMapping("/{courseId}/sessions")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse schedule(@PathVariable UUID courseId, @Valid @RequestBody SessionRequest request) {
        return timetable.schedule(courseId, request);
    }

    @PutMapping("/sessions/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public SessionResponse reschedule(@PathVariable UUID id, @Valid @RequestBody SessionRequest request) {
        return timetable.reschedule(id, request);
    }

    @DeleteMapping("/sessions/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable UUID id) {
        timetable.cancel(id);
    }
}
