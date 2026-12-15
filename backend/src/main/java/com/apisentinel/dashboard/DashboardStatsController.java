package com.apisentinel.dashboard;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardStatsController {
    private final DashboardStatsService service;
    public DashboardStatsController(DashboardStatsService service) { this.service = service; }
    @GetMapping("/stats")
    public DashboardStats stats(Authentication auth) { return service.get(auth.getName()); }
}
