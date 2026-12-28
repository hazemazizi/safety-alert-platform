package com.safetyalert.analytics.stats;

import com.safetyalert.analytics.event.AlertStatus;
import com.safetyalert.analytics.event.AlertType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
@PreAuthorize("hasAnyRole('RESPONDER', 'ADMIN')")
class StatsController {

    record Summary(long total, Map<AlertStatus, Long> byStatus, Map<AlertType, Long> byType) {
    }

    private final StatsRepository stats;
    private final ZoneId zone;

    StatsController(StatsRepository stats, @Value("${app.time-zone}") ZoneId zone) {
        this.stats = stats;
        this.zone = zone;
    }

    @GetMapping("/summary")
    Summary summary() {
        Map<AlertStatus, Long> byStatus = stats.countByStatus();
        long total = byStatus.values().stream().mapToLong(Long::longValue).sum();
        return new Summary(total, byStatus, stats.countByType());
    }

    /** The last days, today included. */
    @GetMapping("/trend")
    List<StatsRepository.DailyCount> trend(@RequestParam(defaultValue = "14") @Min(1) @Max(90) int days) {
        LocalDate today = LocalDate.now(zone);
        return stats.createdPerDay(today.minusDays(days - 1), today, zone);
    }

    @GetMapping("/response-times")
    StatsRepository.ResponseTimes responseTimes() {
        return stats.responseTimes();
    }
}
