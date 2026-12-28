package com.safetyalert.alerts.triage;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class TriageController {

    record TriageRequest(@NotBlank @Size(min = 10, max = 1000) String description) {
    }

    private final TriageService triage;

    TriageController(TriageService triage) {
        this.triage = triage;
    }

    /** Any signed-in user: suggests a type, a severity and key facts for a report that isn't sent yet. */
    @PostMapping("/api/alerts/triage")
    TriageResult suggest(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TriageRequest request) {
        return triage.suggest(UUID.fromString(jwt.getSubject()), request.description());
    }
}
