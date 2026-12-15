package com.apisentinel.incident;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/v1/incidents")
public class IncidentController {
    private final IncidentQueryService service;
    public IncidentController(IncidentQueryService service) { this.service = service; }

    @GetMapping
    public IncidentPage list(Authentication auth, @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) IncidentStatus status) {
        return service.list(auth.getName(), page, size, status);
    }
    @GetMapping("/open")
    public IncidentPage open(Authentication auth, @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.open(auth.getName(), page, size);
    }
    @GetMapping("/recent")
    public List<IncidentResponse> recent(Authentication auth, @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit,
            @RequestParam(required = false) IncidentStatus status) {
        return service.recent(auth.getName(), limit, status);
    }
    @GetMapping("/{id}")
    public IncidentResponse get(Authentication auth, @PathVariable UUID id) { return service.get(auth.getName(), id); }
}
