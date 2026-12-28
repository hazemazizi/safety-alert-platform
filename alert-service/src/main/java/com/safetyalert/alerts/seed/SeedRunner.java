package com.safetyalert.alerts.seed;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * With the "seed" profile the service adds the demo alerts and stops. The normal, running service then finds
 * their events in the outbox and sends them. Used by scripts/seed.ps1.
 */
@Component
@Profile("seed")
class SeedRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedRunner.class);

    private final DemoAlerts alerts;
    private final UUID reporterId;
    private final UUID responderId;
    private final ConfigurableApplicationContext context;

    SeedRunner(DemoAlerts alerts, @Value("${SEED_REPORTER_ID}") UUID reporterId,
               @Value("${SEED_RESPONDER_ID}") UUID responderId, ConfigurableApplicationContext context) {
        this.alerts = alerts;
        this.reporterId = reporterId;
        this.responderId = responderId;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info(alerts.insert(reporterId, responderId)
                ? "Added the demo alerts" : "The demo alerts are already there, nothing added");
        context.close();
    }
}
