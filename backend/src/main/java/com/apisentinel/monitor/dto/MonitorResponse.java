package com.apisentinel.monitor.dto;

import com.apisentinel.monitor.Monitor;
import com.apisentinel.monitor.HttpMethod;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
public record MonitorResponse(UUID id, String name, String url, HttpMethod httpMethod,
        int checkIntervalSeconds, int timeoutMs, Set<Integer> expectedStatusCodes,
        int responseTimeThresholdMs, boolean enabled, Instant createdAt) {
    public static MonitorResponse from(Monitor m) {
        return new MonitorResponse(m.getId(), m.getName(), m.getUrl(), m.getHttpMethod(), m.getCheckIntervalSeconds(),
                m.getTimeoutMs(), m.getExpectedStatusCodes(), m.getResponseTimeThresholdMs(), m.isEnabled(), m.getCreatedAt());
    }
}
