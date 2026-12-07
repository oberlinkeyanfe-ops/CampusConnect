package cm.uy1.campusconnect.course.timetable;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Salle où se tiennent les séances : amphithéâtre, salle de cours ou laboratoire. */
@Entity
@Table(name = "rooms")
public class Room {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 120)
    private String building;

    @Column(nullable = false)
    private int capacity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private RoomType type;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Room() {
    }

    public Room(String code, String name, String building, int capacity, RoomType type, Instant now) {
        this.id = UUID.randomUUID();
        this.code = code;
        this.active = true;
        this.createdAt = now;
        describe(name, building, capacity, type, true);
    }

    public void describe(String name, String building, int capacity, RoomType type, boolean active) {
        this.name = name;
        this.building = building;
        this.capacity = capacity;
        this.type = type;
        this.active = active;
    }

    /** Une salle convient si elle peut asseoir tout l'effectif prévu du cours. */
    public boolean seats(int headcount) {
        return capacity >= headcount;
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getBuilding() {
        return building;
    }

    public int getCapacity() {
        return capacity;
    }

    public RoomType getType() {
        return type;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
