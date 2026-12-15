package com.apisentinel.monitor;

import com.apisentinel.monitor.dto.*;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/monitors")
public class MonitorController {
    private final MonitorService service;
    public MonitorController(MonitorService service) { this.service = service; }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public MonitorResponse create(Authentication auth, @Valid @RequestBody MonitorRequest request) { return service.create(auth.getName(), request); }
    @GetMapping public List<MonitorResponse> list(Authentication auth) { return service.list(auth.getName()); }
    @GetMapping("/{id}") public MonitorResponse get(Authentication auth, @PathVariable UUID id) { return service.get(auth.getName(), id); }
    @PutMapping("/{id}") public MonitorResponse update(Authentication auth, @PathVariable UUID id, @Valid @RequestBody MonitorRequest request) { return service.update(auth.getName(), id, request); }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication auth, @PathVariable UUID id) { service.delete(auth.getName(), id); }
    @PatchMapping("/{id}/enabled")
    public MonitorResponse enabled(Authentication auth, @PathVariable UUID id, @Valid @RequestBody EnabledRequest request) { return service.setEnabled(auth.getName(), id, request.enabled()); }
}
