package cm.uy1.campusconnect.enrollment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class CourseSeatsTest {

    @Test
    void newCounterIsEmpty() {
        CourseSeats seats = new CourseSeats() {
        };
        assertThat(seats.getCourseId()).isNull();
        assertThat(seats.getCapacity()).isZero();
        assertThat(seats.getEnrolled()).isZero();
    }

    @Test
    void enrollmentOwnership() {
        UUID student = UUID.randomUUID();
        Enrollment enrollment = new Enrollment(student, UUID.randomUUID()) {
        };
        assertThat(enrollment.belongsTo(student)).isTrue();
        assertThat(enrollment.belongsTo(UUID.randomUUID())).isFalse();
        assertThat(new Enrollment() {
        }.getId()).isNull();
    }
}
