-- reporter_id and responder_id are user ids from user-service. They are not foreign keys, because
-- users are in another service's database.
CREATE TABLE alerts (
    id              UUID PRIMARY KEY,
    type            VARCHAR(20)      NOT NULL CHECK (type IN ('FIRE', 'MEDICAL', 'ACCIDENT', 'THREAT', 'OTHER')),
    severity        VARCHAR(20)      NOT NULL CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    description     VARCHAR(1000),
    latitude        DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude       DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    reporter_id     UUID             NOT NULL,
    responder_id    UUID,
    status          VARCHAR(20)      NOT NULL CHECK (status IN ('OPEN', 'ACKNOWLEDGED', 'RESOLVED')),
    created_at      TIMESTAMPTZ      NOT NULL,
    acknowledged_at TIMESTAMPTZ,
    resolved_at     TIMESTAMPTZ
);

CREATE INDEX idx_alerts_status_created_at ON alerts (status, created_at);
CREATE INDEX idx_alerts_reporter_id ON alerts (reporter_id);
