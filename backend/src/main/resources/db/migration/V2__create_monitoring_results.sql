CREATE TABLE monitoring_results (
    id UUID PRIMARY KEY,
    monitor_id UUID NOT NULL,
    checked_at TIMESTAMP WITH TIME ZONE NOT NULL,
    http_status_code INTEGER,
    response_time_ms BIGINT NOT NULL,
    check_status VARCHAR(8) NOT NULL,
    error_type VARCHAR(40),
    error_message VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_monitoring_results_monitor FOREIGN KEY (monitor_id) REFERENCES monitors(id) ON DELETE CASCADE,
    CONSTRAINT ck_monitoring_results_http_status CHECK (http_status_code IS NULL OR http_status_code BETWEEN 100 AND 599),
    CONSTRAINT ck_monitoring_results_response_time CHECK (response_time_ms >= 0),
    CONSTRAINT ck_monitoring_results_status CHECK (check_status IN ('UP', 'DOWN'))
);

CREATE INDEX ix_monitoring_results_monitor_checked ON monitoring_results(monitor_id, checked_at DESC);
CREATE INDEX ix_monitoring_results_monitor_status_checked ON monitoring_results(monitor_id, check_status, checked_at DESC);
