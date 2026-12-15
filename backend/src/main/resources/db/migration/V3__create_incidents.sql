CREATE TABLE incidents (
    id UUID PRIMARY KEY,
    monitor_id UUID NOT NULL,
    open_monitor_key UUID,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    resolved_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(10) NOT NULL,
    failure_reason VARCHAR(500) NOT NULL,
    duration_ms BIGINT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_incidents_monitor FOREIGN KEY (monitor_id) REFERENCES monitors(id) ON DELETE CASCADE,
    CONSTRAINT fk_incidents_open_monitor FOREIGN KEY (open_monitor_key) REFERENCES monitors(id) ON DELETE CASCADE,
    CONSTRAINT uq_incidents_open_monitor UNIQUE (open_monitor_key),
    CONSTRAINT ck_incidents_status CHECK (status IN ('OPEN', 'RESOLVED')),
    CONSTRAINT ck_incidents_timestamps CHECK (
        (status = 'OPEN' AND resolved_at IS NULL AND duration_ms IS NULL AND open_monitor_key IS NOT NULL AND open_monitor_key = monitor_id)
        OR (status = 'RESOLVED' AND resolved_at IS NOT NULL AND duration_ms IS NOT NULL AND duration_ms >= 0 AND open_monitor_key IS NULL)
    )
);

CREATE INDEX ix_incidents_monitor_started ON incidents(monitor_id, started_at DESC);
CREATE INDEX ix_incidents_status_started ON incidents(status, started_at DESC);
