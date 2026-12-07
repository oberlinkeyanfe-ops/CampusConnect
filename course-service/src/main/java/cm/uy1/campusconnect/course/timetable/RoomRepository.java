package cm.uy1.campusconnect.course.timetable;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomRepository extends JpaRepository<Room, UUID> {

    boolean existsByCode(String code);

    List<Room> findAllByOrderByCodeAsc();
}
