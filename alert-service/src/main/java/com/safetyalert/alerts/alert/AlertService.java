package com.safetyalert.alerts.alert;

import com.safetyalert.alerts.event.AlertEvent;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
class AlertService {

    record NearbyAlert(Alert alert, double distanceKm) {
    }

    private final AlertRepository alerts;
    private final ApplicationEventPublisher events;

    AlertService(AlertRepository alerts, ApplicationEventPublisher events) {
        this.alerts = alerts;
        this.events = events;
    }

    @Transactional
    Alert report(Alert alert) {
        Alert saved = alerts.save(alert);
        events.publishEvent(AlertEvent.from(saved));
        return saved;
    }

    List<Alert> reportedBy(UUID reporterId) {
        return alerts.findByReporterIdOrderByCreatedAtDesc(reporterId);
    }

    /** Closest first. */
    List<NearbyAlert> nearby(SearchArea area, AlertStatus status) {
        return alerts.findByStatusAndLatitudeBetweenAndLongitudeBetween(
                        status, area.south(), area.north(), area.west(), area.east()).stream()
                .map(alert -> new NearbyAlert(alert, area.distanceKm(alert.getLatitude(), alert.getLongitude())))
                .filter(nearby -> nearby.distanceKm() <= area.radiusKm())
                .sorted(Comparator.comparingDouble(NearbyAlert::distanceKm))
                .toList();
    }

    Page<Alert> list(int page, int size) {
        return alerts.findAll(PageRequest.of(page, size, Sort.by("createdAt", "id").descending()));
    }

    @Transactional
    Alert acknowledge(UUID id, UUID responderId) {
        Alert alert = getForChange(id, AlertStatus.OPEN);
        alert.acknowledge(responderId);
        events.publishEvent(AlertEvent.from(alert));
        return alert;
    }

    @Transactional
    Alert resolve(UUID id) {
        Alert alert = getForChange(id, AlertStatus.ACKNOWLEDGED);
        alert.resolve();
        events.publishEvent(AlertEvent.from(alert));
        return alert;
    }

    private Alert getForChange(UUID id, AlertStatus expected) {
        Alert alert = alerts.findForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alert not found"));
        if (alert.getStatus() != expected) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The alert is " + alert.getStatus() + ", but must be " + expected);
        }
        return alert;
    }
}
