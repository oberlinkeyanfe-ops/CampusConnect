package cm.uy1.campusconnect.student.photo;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Photo d'identité normalisée d'un étudiant. Une ligne au plus par dossier. */
@Entity
@Table(name = "student_photos")
public class StudentPhoto {

    @Id
    @Column(name = "student_id")
    private UUID studentId;

    @Column(nullable = false, columnDefinition = "BYTEA")
    private byte[] content;

    @Column(name = "content_type", nullable = false, length = 40)
    private String contentType;

    @Column(nullable = false)
    private int width;

    @Column(nullable = false)
    private int height;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected StudentPhoto() {
    }

    public StudentPhoto(UUID studentId, PhotoPolicy.NormalizedPhoto photo, Instant now) {
        this.studentId = studentId;
        replace(photo, now);
    }

    public void replace(PhotoPolicy.NormalizedPhoto photo, Instant now) {
        this.content = photo.content();
        this.contentType = photo.contentType();
        this.width = photo.width();
        this.height = photo.height();
        this.updatedAt = now;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public byte[] getContent() {
        return content;
    }

    public String getContentType() {
        return contentType;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
