CREATE TABLE innings_summary_jobs (
 cycle_id BIGINT NOT NULL,
 innings INT NOT NULL,
 attempts INT NOT NULL DEFAULT 0,
 status VARCHAR(16) NOT NULL DEFAULT 'pending',
 available_at TIMESTAMP WITH TIME ZONE NOT NULL,
 PRIMARY KEY(cycle_id,innings),
 FOREIGN KEY(cycle_id,innings) REFERENCES innings_summaries(cycle_id,innings)
);
