package com.apisentinel.monitoring;

import com.apisentinel.monitor.Monitor;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "monitoring_results", indexes = {
        @Index(name = "ix_monitoring_results_monitor_checked", columnList = "monitor_id, checked_at"),
        @Index(name = "ix_monitoring_results_monitor_status_checked", columnList = "monitor_id, check_status, checked_at")
})
public class MonitoringResult {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "monitor_id", nullable = false)
    private Monitor monitor;
    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt;
    @Column(name = "http_status_code")
    private Integer httpStatusCode;
    @Column(name = "response_time_ms", nullable = false)
    private long responseTimeMs;
    @Enumerated(EnumType.STRING) @Column(name = "check_status", nullable = false, length = 8)
    private CheckStatus status;
    @Enumerated(EnumType.STRING) @Column(name = "error_type", length = 40)
    private ErrorType errorType;
    @Column(name = "error_message", length = 500)
    private String errorMessage;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected MonitoringResult() { }
    public MonitoringResult(Monitor monitor, Instant checkedAt, Integer httpStatusCode, long responseTimeMs,
                            CheckStatus status, ErrorType errorType, String errorMessage) {
        this.monitor = monitor; this.checkedAt = checkedAt; this.httpStatusCode = httpStatusCode;
        this.responseTimeMs = responseTimeMs; this.status = status; this.errorType = errorType;
        this.errorMessage = errorMessage;
    }
    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
    public UUID getId() { return id; }
    public Monitor getMonitor() { return monitor; }
    public Instant getCheckedAt() { return checkedAt; }
    public Integer getHttpStatusCode() { return httpStatusCode; }
    public long getResponseTimeMs() { return responseTimeMs; }
    public CheckStatus getStatus() { return status; }
    public ErrorType getErrorType() { return errorType; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getCreatedAt() { return createdAt; }
}
