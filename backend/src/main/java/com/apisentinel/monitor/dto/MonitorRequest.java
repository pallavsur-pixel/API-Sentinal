package com.apisentinel.monitor.dto;

import com.apisentinel.monitor.HttpMethod;
import jakarta.validation.constraints.*;
import java.util.Set;

public record MonitorRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 2048) String url,
        @NotNull HttpMethod httpMethod,
        @Min(30) @Max(86400) int checkIntervalSeconds,
        @Min(100) @Max(120000) int timeoutMs,
        @NotEmpty @Size(max = 20) Set<@Min(100) @Max(599) Integer> expectedStatusCodes,
        @Min(1) @Max(120000) int responseTimeThresholdMs) { }
