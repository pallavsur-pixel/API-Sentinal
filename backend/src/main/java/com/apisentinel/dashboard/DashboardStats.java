package com.apisentinel.dashboard;
public record DashboardStats(long totalMonitors, long activeMonitors, long currentlyUpMonitors,
        long currentlyDownMonitors, long totalIncidents, long openIncidents, long resolvedIncidents) { }
