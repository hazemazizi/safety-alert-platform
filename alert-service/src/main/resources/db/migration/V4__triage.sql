-- Filled when the citizen used the suggestion of the triage (AI or keyword rules) while reporting.
-- suggested_type and suggested_severity keep what was suggested, so we can measure how often people change it.
ALTER TABLE alerts
    ADD COLUMN key_facts          VARCHAR(400),
    ADD COLUMN triage_source      VARCHAR(10) CHECK (triage_source IN ('AI', 'RULES')),
    ADD COLUMN suggested_type     VARCHAR(20) CHECK (suggested_type IN ('FIRE', 'MEDICAL', 'ACCIDENT', 'THREAT', 'OTHER')),
    ADD COLUMN suggested_severity VARCHAR(20) CHECK (suggested_severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL'));
