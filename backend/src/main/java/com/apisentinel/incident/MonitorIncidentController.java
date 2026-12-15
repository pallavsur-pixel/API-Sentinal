package com.apisentinel.incident;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/v1/monitors/{monitorId}/incidents")
public class MonitorIncidentController {
    private final IncidentQueryService service;
    public MonitorIncidentController(IncidentQueryService service) { this.service = service; }
    @GetMapping
    public IncidentPage list(Authentication auth, @PathVariable UUID monitorId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) IncidentStatus status) {
        return service.forMonitor(auth.getName(), monitorId, page, size, status);
    }
}
