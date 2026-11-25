package cm.uy1.campusconnect.student.web.dto;

import java.util.Map;

public record StudentStatsResponse(long total, Map<String, Long> byLevel) {
}
