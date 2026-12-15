CREATE TABLE users (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_users_email UNIQUE (email)
);

CREATE TABLE monitors (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    url VARCHAR(2048) NOT NULL,
    http_method VARCHAR(10) NOT NULL DEFAULT 'GET',
    check_interval_seconds INTEGER NOT NULL,
    timeout_ms INTEGER NOT NULL,
    response_time_threshold_ms INTEGER NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    user_id UUID NOT NULL,
    CONSTRAINT fk_monitors_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT ck_monitor_method CHECK (http_method IN ('GET', 'POST')),
    CONSTRAINT ck_monitor_interval CHECK (check_interval_seconds BETWEEN 30 AND 86400),
    CONSTRAINT ck_monitor_timeout CHECK (timeout_ms BETWEEN 100 AND 120000),
    CONSTRAINT ck_monitor_response_threshold CHECK (response_time_threshold_ms BETWEEN 1 AND 120000)
);

CREATE INDEX ix_monitors_user_id ON monitors(user_id);
CREATE INDEX ix_monitors_enabled ON monitors(enabled);

CREATE TABLE monitor_expected_status_codes (
    monitor_id UUID NOT NULL,
    status_code INTEGER NOT NULL,
    CONSTRAINT fk_expected_status_monitor FOREIGN KEY (monitor_id) REFERENCES monitors(id) ON DELETE CASCADE,
    CONSTRAINT ck_expected_status_code CHECK (status_code BETWEEN 100 AND 599),
    CONSTRAINT pk_monitor_expected_status PRIMARY KEY (monitor_id, status_code)
);
