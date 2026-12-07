package cm.uy1.campusconnect.course.timetable;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonFormat;

import cm.uy1.campusconnect.course.domain.Course;
import cm.uy1.campusconnect.course.domain.Level;
import cm.uy1.campusconnect.course.domain.Semester;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class TimetableDtos {

    private TimetableDtos() {
    }

    public record CreateRoomRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9-]{2,20}$", message = "2 a 20 caracteres : lettres, chiffres ou tiret")
            String code,
            @NotBlank @Size(min = 2, max = 120) String name,
            @Size(max = 120) String building,
            @NotNull @Min(1) @Max(5000) Integer capacity,
            @NotNull RoomType type) {
    }

    public record UpdateRoomRequest(
            @NotBlank @Size(min = 2, max = 120) String name,
            @Size(max = 120) String building,
            @NotNull @Min(1) @Max(5000) Integer capacity,
            @NotNull RoomType type,
            @NotNull Boolean active) {
    }

    public record RoomResponse(UUID id, String code, String name, String building, int capacity, RoomType type,
                               boolean active) {

        public static RoomResponse from(Room room) {
            return new RoomResponse(room.getId(), room.getCode(), room.getName(), room.getBuilding(),
                    room.getCapacity(), room.getType(), room.isActive());
        }
    }

    public record SessionRequest(
            @NotNull UUID roomId,
            @NotNull DayOfWeek dayOfWeek,
            @NotNull @JsonFormat(pattern = "HH:mm") LocalTime startTime,
            @NotNull @JsonFormat(pattern = "HH:mm") LocalTime endTime,
            @NotNull SessionType type) {
    }

    public record SessionResponse(
            UUID id,
            UUID courseId,
            String courseCode,
            String courseTitle,
            Semester semester,
            Level level,
            String program,
            UUID lecturerId,
            String lecturerName,
            UUID roomId,
            String roomCode,
            String roomName,
            String building,
            DayOfWeek dayOfWeek,
            @JsonFormat(pattern = "HH:mm") LocalTime startTime,
            @JsonFormat(pattern = "HH:mm") LocalTime endTime,
            SessionType type) {

        public static SessionResponse from(ClassSession session) {
            Course course = session.getCourse();
            Room room = session.getRoom();
            return new SessionResponse(session.getId(), course.getId(), course.getCode(), course.getTitle(),
                    course.getSemester(), course.getLevel(), course.getProgram(), course.getLecturerId(),
                    course.getLecturerName(), room.getId(), room.getCode(), room.getName(), room.getBuilding(),
                    session.getDayOfWeek(), session.getStartTime(), session.getEndTime(), session.getType());
        }
    }
}
