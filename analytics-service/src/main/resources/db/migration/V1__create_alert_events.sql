CREATE TABLE alert_events (
    message_id   UUID PRIMARY KEY,
    alert_id     UUID             NOT NULL,
    type         VARCHAR(20)      NOT NULL,
    severity     VARCHAR(20)      NOT NULL,
    status       VARCHAR(20)      NOT NULL,
    latitude     DOUBLE PRECISION NOT NULL,
    longitude    DOUBLE PRECISION NOT NULL,
    reporter_id  UUID             NOT NULL,
    responder_id UUID,
    occurred_at  TIMESTAMPTZ      NOT NULL
);

CREATE INDEX idx_alert_events_alert_id ON alert_events (alert_id, occurred_at);
CREATE INDEX idx_alert_events_status_occurred_at ON alert_events (status, occurred_at);
