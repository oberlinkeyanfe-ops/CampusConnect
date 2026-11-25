package cm.uy1.campusconnect.student.demo;

import java.util.UUID;

public record DemoAccount(UUID userId, String role, String email, String displayName, String detail) {
}
