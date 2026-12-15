package com.apisentinel.incident;

import com.apisentinel.monitor.Monitor;
import jakarta.persistence.*;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "incidents", indexes = {
        @Index(name = "ix_incidents_monitor_started", columnList = "monitor_id, started_at"),
        @Index(name = "ix_incidents_status_started", columnList = "status, started_at")
}, uniqueConstraints = @UniqueConstraint(name = "uq_incidents_open_monitor", columnNames = "open_monitor_key"))
public class Incident {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "monitor_id", nullable = false)
    private Monitor monitor;
    @Column(name = "open_monitor_key")
    private UUID openMonitorKey;
    @Column(name = "started_at", nullable = false)
    private Instant startedAt;
    @Column(name = "resolved_at")
    private Instant resolvedAt;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10)
    private IncidentStatus status;
    @Column(name = "failure_reason", nullable = false, length = 500)
    private String failureReason;
    @Column(name = "duration_ms")
    private Long durationMs;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Incident() { }
    public Incident(Monitor monitor, Instant startedAt, String failureReason) {
        this.monitor = monitor; this.startedAt = startedAt; this.failureReason = failureReason;
        this.status = IncidentStatus.OPEN; this.openMonitorKey = monitor.getId();
    }
    public void resolve(Instant at) {
        if (status != IncidentStatus.OPEN) return;
        this.resolvedAt = at.isBefore(startedAt) ? startedAt : at;
        this.durationMs = Duration.between(startedAt, resolvedAt).toMillis();
        this.status = IncidentStatus.RESOLVED;
        this.openMonitorKey = null;
    }
    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
    public UUID getId() { return id; }
    public Monitor getMonitor() { return monitor; }
    public UUID getMonitorId() { return monitor.getId(); }
    public String getMonitorName() { return monitor.getName(); }
    public Instant getStartedAt() { return startedAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public IncidentStatus getStatus() { return status; }
    public String getFailureReason() { return failureReason; }
    public Long getDurationMs() { return durationMs; }
    public Instant getCreatedAt() { return createdAt; }
}
