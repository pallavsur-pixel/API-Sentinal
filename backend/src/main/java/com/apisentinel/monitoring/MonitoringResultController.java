package com.apisentinel.monitoring;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/v1/monitors/{monitorId}/results")
public class MonitoringResultController {
    private final MonitoringResultService service;
    public MonitoringResultController(MonitoringResultService service) { this.service = service; }

    @GetMapping("/latest")
    public MonitoringResultResponse latest(Authentication auth, @PathVariable UUID monitorId) {
        return service.latest(auth.getName(), monitorId);
    }
    @GetMapping("/recent")
    public List<MonitoringResultResponse> recent(Authentication auth, @PathVariable UUID monitorId,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit,
            @RequestParam(required = false) CheckStatus status) {
        return service.recent(auth.getName(), monitorId, limit, status);
    }
    @GetMapping
    public MonitoringHistoryPage history(Authentication auth, @PathVariable UUID monitorId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) CheckStatus status) {
        return service.history(auth.getName(), monitorId, page, size, status);
    }
}
