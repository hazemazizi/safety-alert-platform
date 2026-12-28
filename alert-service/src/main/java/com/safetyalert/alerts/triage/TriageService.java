package com.safetyalert.alerts.triage;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Uses the language model when it is set up, and the keyword rules when it isn't or when it fails. */
@Service
public class TriageService {

    private static final Logger log = LoggerFactory.getLogger(TriageService.class);
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final LlmTriage llm;
    private final RuleTriage rules;
    private final int perUserPerMinute;
    private final Map<UUID, Deque<Instant>> recent = new ConcurrentHashMap<>();

    TriageService(LlmTriage llm, RuleTriage rules, TriageProperties settings) {
        this.llm = llm;
        this.rules = rules;
        this.perUserPerMinute = settings.perUserPerMinute();
    }

    /** The description itself is never logged: only which source answered and how long it took. */
    public TriageResult suggest(UUID userId, String description) {
        allow(userId);
        long started = System.nanoTime();
        TriageResult result = null;
        if (llm.enabled()) {
            try {
                result = llm.suggest(description);
            } catch (RuntimeException e) {
                log.warn("AI triage failed ({}), using the rules", e.getClass().getSimpleName());
            }
        }
        if (result == null) {
            result = rules.suggest(description);
        }
        log.info("Triage by {} in {} ms", result.source(), (System.nanoTime() - started) / 1_000_000);
        return result;
    }

    private void allow(UUID userId) {
        Instant now = Instant.now();
        Deque<Instant> times = recent.computeIfAbsent(userId, id -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && times.peekFirst().isBefore(now.minus(WINDOW))) {
                times.pollFirst();
            }
            if (times.size() >= perUserPerMinute) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "Too many suggestions asked; try again in a minute");
            }
            times.addLast(now);
        }
    }
}
