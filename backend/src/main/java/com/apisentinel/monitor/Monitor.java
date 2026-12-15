package com.apisentinel.monitor;

import com.apisentinel.user.User;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "monitors", indexes = {@Index(name = "ix_monitors_user_id", columnList = "user_id"), @Index(name = "ix_monitors_enabled", columnList = "enabled")})
public class Monitor {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false, length = 120)
    private String name;
    @Column(nullable = false, length = 2048)
    private String url;
    @Enumerated(EnumType.STRING) @Column(name = "http_method", nullable = false, length = 10)
    private HttpMethod httpMethod;
    @Column(name = "check_interval_seconds", nullable = false)
    private int checkIntervalSeconds;
    @Column(name = "timeout_ms", nullable = false)
    private int timeoutMs;
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "monitor_expected_status_codes", joinColumns = @JoinColumn(name = "monitor_id"))
    @Column(name = "status_code", nullable = false)
    private Set<Integer> expectedStatusCodes = new HashSet<>();
    @Column(name = "response_time_threshold_ms", nullable = false)
    private int responseTimeThresholdMs;
    @Column(nullable = false)
    private boolean enabled;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    protected Monitor() { }
    public Monitor(String name, String url, HttpMethod httpMethod, int interval, int timeout,
                   Set<Integer> expectedStatusCodes, int responseThreshold, User user) {
        update(name, url, httpMethod, interval, timeout, expectedStatusCodes, responseThreshold);
        this.user = user; this.enabled = true;
    }
    public void update(String name, String url, HttpMethod httpMethod, int interval, int timeout,
                       Set<Integer> expectedStatusCodes, int responseThreshold) {
        this.name = name; this.url = url; this.httpMethod = httpMethod; this.checkIntervalSeconds = interval;
        this.timeoutMs = timeout; this.expectedStatusCodes = new HashSet<>(expectedStatusCodes);
        this.responseTimeThresholdMs = responseThreshold;
    }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getUrl() { return url; }
    public HttpMethod getHttpMethod() { return httpMethod; }
    public int getCheckIntervalSeconds() { return checkIntervalSeconds; }
    public int getTimeoutMs() { return timeoutMs; }
    public Set<Integer> getExpectedStatusCodes() { return Set.copyOf(expectedStatusCodes); }
    public int getResponseTimeThresholdMs() { return responseTimeThresholdMs; }
    public boolean isEnabled() { return enabled; }
    public Instant getCreatedAt() { return createdAt; }
}
