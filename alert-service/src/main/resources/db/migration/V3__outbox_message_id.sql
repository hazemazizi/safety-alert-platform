-- Consumers use the message id to skip duplicates, so it must stay unique even if this database is recreated.
ALTER TABLE outbox_events ADD COLUMN message_id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE outbox_events ALTER COLUMN message_id DROP DEFAULT;
