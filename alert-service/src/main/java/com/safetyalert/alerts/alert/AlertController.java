package com.safetyalert.alerts.alert;

import com.safetyalert.alerts.triage.TriageResult;
import com.safetyalert.alerts.triage.TriageSource;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alerts")
class AlertController {

    record ReportRequest(
            @NotNull AlertType type,
            @NotNull Severity severity,
            @Size(max = 1000) String description,
            @NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng,
            // Optional: what the triage suggested, sent back by the report form.
            @Size(max = TriageResult.MAX_FACTS)
            List<@NotBlank @Size(max = TriageResult.MAX_FACT_LENGTH) @Pattern(regexp = "[^\\r\\n]*") String> keyFacts,
            TriageSource triageSource,
            AlertType suggestedType,
            Severity suggestedSeverity) {
    }

    record AlertResponse(UUID id, AlertType type, Severity severity, String description, double lat, double lng,
                         UUID reporterId, UUID responderId, AlertStatus status, Instant createdAt,
                         Instant acknowledgedAt, Instant resolvedAt, List<String> keyFacts,
                         TriageSource triageSource) {

        static AlertResponse from(Alert alert) {
            return new AlertResponse(alert.getId(), alert.getType(), alert.getSeverity(), alert.getDescription(),
                    alert.getLatitude(), alert.getLongitude(), alert.getReporterId(), alert.getResponderId(),
                    alert.getStatus(), alert.getCreatedAt(), alert.getAcknowledgedAt(), alert.getResolvedAt(),
                    alert.getKeyFacts(), alert.getTriageSource());
        }
    }

    record NearbyResponse(double distanceKm, AlertResponse alert) {
    }

    record AlertPage(List<AlertResponse> items, int page, int size, long total) {
    }

    private final AlertService alerts;

    AlertController(AlertService alerts) {
        this.alerts = alerts;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    AlertResponse report(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ReportRequest request) {
        Alert alert = new Alert(request.type(), request.severity(), request.description(), request.lat(),
                request.lng(), userId(jwt));
        if (request.triageSource() != null) {
            alert.recordTriage(request.triageSource(), request.suggestedType(), request.suggestedSeverity(),
                    request.keyFacts() == null ? List.of() : request.keyFacts().stream().map(String::strip).toList());
        }
        return AlertResponse.from(alerts.report(alert));
    }

    @GetMapping("/mine")
    List<AlertResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return alerts.reportedBy(userId(jwt)).stream().map(AlertResponse::from).toList();
    }

    @GetMapping("/nearby")
    @PreAuthorize("hasAnyRole('RESPONDER', 'ADMIN')")
    List<NearbyResponse> nearby(@RequestParam @DecimalMin("-90") @DecimalMax("90") double lat,
                                @RequestParam @DecimalMin("-180") @DecimalMax("180") double lng,
                                @RequestParam(defaultValue = "5") @DecimalMin("0.1") @DecimalMax("100")
                                double radiusKm,
                                @RequestParam(defaultValue = "OPEN") AlertStatus status) {
        return alerts.nearby(new SearchArea(lat, lng, radiusKm), status).stream()
                .map(nearby -> new NearbyResponse(nearby.distanceKm(), AlertResponse.from(nearby.alert())))
                .toList();
    }

    @PostMapping("/{id}/acknowledge")
    @PreAuthorize("hasAnyRole('RESPONDER', 'ADMIN')")
    AlertResponse acknowledge(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return AlertResponse.from(alerts.acknowledge(id, userId(jwt)));
    }

    @PostMapping("/{id}/resolve")
    @PreAuthorize("hasAnyRole('RESPONDER', 'ADMIN')")
    AlertResponse resolve(@PathVariable UUID id) {
        return AlertResponse.from(alerts.resolve(id));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    AlertPage list(@RequestParam(defaultValue = "0") @Min(0) int page,
                   @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Page<Alert> result = alerts.list(page, size);
        return new AlertPage(result.map(AlertResponse::from).getContent(), page, size, result.getTotalElements());
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
