package cm.uy1.campusconnect.course.timetable;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import cm.uy1.campusconnect.course.domain.Level;
import cm.uy1.campusconnect.course.domain.Semester;

/**
 * Deux créneaux [a, b[ et [c, d[ se chevauchent si a &lt; d et c &lt; b : deux séances qui se suivent
 * (10 h – 12 h puis 12 h – 14 h) ne sont donc pas en conflit.
 */
public interface ClassSessionRepository extends JpaRepository<ClassSession, UUID> {

    String OVERLAP = " and s.dayOfWeek = :day and c.semester = :semester"
            + " and s.startTime < :end and s.endTime > :start"
            + " and (:exclude is null or s.id <> :exclude)";

    @Query("select s from ClassSession s join fetch s.course c join fetch s.room"
            + " where s.room.id = :roomId" + OVERLAP)
    List<ClassSession> overlappingInRoom(@Param("roomId") UUID roomId, @Param("day") DayOfWeek day,
                                         @Param("semester") Semester semester, @Param("start") LocalTime start,
                                         @Param("end") LocalTime end, @Param("exclude") UUID exclude);

    @Query("select s from ClassSession s join fetch s.course c join fetch s.room"
            + " where c.lecturerId = :lecturerId" + OVERLAP)
    List<ClassSession> overlappingForLecturer(@Param("lecturerId") UUID lecturerId, @Param("day") DayOfWeek day,
                                              @Param("semester") Semester semester, @Param("start") LocalTime start,
                                              @Param("end") LocalTime end, @Param("exclude") UUID exclude);

    /** Séances suivies par la même promotion : même filière, même niveau, même semestre. */
    @Query("select s from ClassSession s join fetch s.course c join fetch s.room"
            + " where c.program = :program and c.level = :level and c.id <> :courseId" + OVERLAP)
    List<ClassSession> overlappingForCohort(@Param("program") String program, @Param("level") Level level,
                                            @Param("courseId") UUID courseId, @Param("day") DayOfWeek day,
                                            @Param("semester") Semester semester, @Param("start") LocalTime start,
                                            @Param("end") LocalTime end, @Param("exclude") UUID exclude);

    @Query("select s from ClassSession s join fetch s.course c join fetch s.room r"
            + " where (:semester is null or c.semester = :semester)"
            + " and (:level is null or c.level = :level)"
            + " and (:program is null or c.program = :program)"
            + " and (:lecturerId is null or c.lecturerId = :lecturerId)"
            + " and (:roomId is null or r.id = :roomId)"
            + " order by s.dayOfWeek, s.startTime, c.code")
    List<ClassSession> search(@Param("semester") Semester semester, @Param("level") Level level,
                              @Param("program") String program, @Param("lecturerId") UUID lecturerId,
                              @Param("roomId") UUID roomId);

    @Query("select s from ClassSession s join fetch s.course c join fetch s.room"
            + " where c.id in :courseIds order by s.dayOfWeek, s.startTime, c.code")
    List<ClassSession> findForCourses(@Param("courseIds") Collection<UUID> courseIds);

    boolean existsByRoomId(UUID roomId);
}
