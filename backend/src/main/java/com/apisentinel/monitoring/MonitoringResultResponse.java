package com.apisentinel.monitoring;

import java.time.Instant;
import java.util.UUID;
public record MonitoringResultResponse(UUID id, UUID monitorId, Instant checkedAt, Integer httpStatusCode,
        long responseTimeMs, CheckStatus status, ErrorType errorType, String errorMessage, Instant createdAt) {
    public static MonitoringResultResponse from(MonitoringResult result) {
        return new MonitoringResultResponse(result.getId(), result.getMonitor().getId(), result.getCheckedAt(),
                result.getHttpStatusCode(), result.getResponseTimeMs(), result.getStatus(), result.getErrorType(),
                result.getErrorMessage(), result.getCreatedAt());
    }
}
