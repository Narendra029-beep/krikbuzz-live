ALTER TABLE push_subscriptions ADD COLUMN last_seq BIGINT NOT NULL DEFAULT 0;
CREATE UNIQUE INDEX push_endpoint_unique ON push_subscriptions(endpoint);
CREATE TABLE push_jobs (
 subscription_id VARCHAR(36) NOT NULL REFERENCES push_subscriptions(id) ON DELETE CASCADE,
 seq BIGINT NOT NULL,
 payload TEXT NOT NULL,
 attempts INT NOT NULL DEFAULT 0,
 status VARCHAR(12) NOT NULL DEFAULT 'pending',
 available_at TIMESTAMP WITH TIME ZONE NOT NULL,
 PRIMARY KEY(subscription_id,seq)
);
CREATE INDEX push_pending ON push_jobs(status,available_at);
