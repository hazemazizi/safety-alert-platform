package com.safetyalert.analytics.stats;

import com.safetyalert.analytics.event.AlertStatus;
import com.safetyalert.analytics.event.AlertType;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The statistics are plain SQL over the stored events: PostgreSQL does the counting. */
@Repository
class StatsRepository {

    record DailyCount(LocalDate date, long count) {
    }

    /** Null when no alert has got that far yet. */
    record ResponseTime(Double averageMinutes, Double medianMinutes) {
    }

    record ResponseTimes(ResponseTime acknowledge, ResponseTime resolve) {
    }

    private final JdbcClient jdbc;

    StatsRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** An alert's current status is the one in its latest event. */
    Map<AlertStatus, Long> countByStatus() {
        Map<AlertStatus, Long> counts = zeros(AlertStatus.class);
        jdbc.sql("""
                SELECT status, count(*) AS alerts
                FROM (SELECT DISTINCT ON (alert_id) status FROM alert_events
                      ORDER BY alert_id, occurred_at DESC) AS latest
                GROUP BY status""")
                .query(row -> {
                    counts.put(AlertStatus.valueOf(row.getString("status")), row.getLong("alerts"));
                });
        return counts;
    }

    Map<AlertType, Long> countByType() {
        Map<AlertType, Long> counts = zeros(AlertType.class);
        jdbc.sql("SELECT type, count(DISTINCT alert_id) AS alerts FROM alert_events GROUP BY type")
                .query(row -> {
                    counts.put(AlertType.valueOf(row.getString("type")), row.getLong("alerts"));
                });
        return counts;
    }

    /** One entry per day, oldest first, including days without alerts. */
    List<DailyCount> createdPerDay(LocalDate from, LocalDate to, ZoneId zone) {
        return jdbc.sql("""
                SELECT CAST(day AS date) AS date, count(message_id) AS count
                FROM generate_series(CAST(:from AS timestamp), CAST(:to AS timestamp), INTERVAL '1 day') AS day
                LEFT JOIN alert_events ON status = 'OPEN'
                    AND occurred_at >= day AT TIME ZONE :zone
                    AND occurred_at < (day + INTERVAL '1 day') AT TIME ZONE :zone
                GROUP BY day
                ORDER BY day""")
                .param("from", from).param("to", to).param("zone", zone.getId())
                .query(DailyCount.class).list();
    }

    /** Both times are measured from the moment the alert was reported. */
    ResponseTimes responseTimes() {
        return jdbc.sql("""
                WITH times AS (
                    SELECT min(occurred_at) FILTER (WHERE status = 'OPEN') AS created,
                           min(occurred_at) FILTER (WHERE status = 'ACKNOWLEDGED') AS acknowledged,
                           min(occurred_at) FILTER (WHERE status = 'RESOLVED') AS resolved
                    FROM alert_events GROUP BY alert_id
                ), minutes AS (
                    SELECT CAST(extract(epoch FROM acknowledged - created) / 60 AS double precision) AS acknowledge,
                           CAST(extract(epoch FROM resolved - created) / 60 AS double precision) AS resolve
                    FROM times
                )
                SELECT avg(acknowledge) AS ack_average,
                       percentile_cont(0.5) WITHIN GROUP (ORDER BY acknowledge) AS ack_median,
                       avg(resolve) AS resolve_average,
                       percentile_cont(0.5) WITHIN GROUP (ORDER BY resolve) AS resolve_median
                FROM minutes""")
                .query((row, index) -> new ResponseTimes(
                        new ResponseTime(row.getObject("ack_average", Double.class),
                                row.getObject("ack_median", Double.class)),
                        new ResponseTime(row.getObject("resolve_average", Double.class),
                                row.getObject("resolve_median", Double.class))))
                .single();
    }

    private static <E extends Enum<E>> Map<E, Long> zeros(Class<E> type) {
        Map<E, Long> counts = new EnumMap<>(type);
        for (E value : type.getEnumConstants()) {
            counts.put(value, 0L);
        }
        return counts;
    }
}
