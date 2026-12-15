package com.apisentinel.monitoring;

import java.time.Instant;
public record MonitoringOutcome(Instant checkedAt, Integer httpStatusCode, long responseTimeMs,
                                CheckStatus status, ErrorType errorType, String errorMessage) { }
