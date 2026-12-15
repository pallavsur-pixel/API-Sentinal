package com.apisentinel.incident;

import java.time.Instant;
import java.util.UUID;
public record IncidentResponse(UUID id, UUID monitorId, String monitorName, Instant startedAt, Instant resolvedAt,
        IncidentStatus status, String failureReason, Long durationMs, Instant createdAt) {
    public static IncidentResponse from(Incident incident) {
        return new IncidentResponse(incident.getId(), incident.getMonitorId(), incident.getMonitorName(), incident.getStartedAt(),
                incident.getResolvedAt(), incident.getStatus(), incident.getFailureReason(), incident.getDurationMs(), incident.getCreatedAt());
    }
}
