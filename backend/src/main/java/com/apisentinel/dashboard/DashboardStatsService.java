package com.apisentinel.dashboard;

import com.apisentinel.incident.IncidentRepository;
import com.apisentinel.incident.IncidentStatus;
import com.apisentinel.common.ApiException;
import com.apisentinel.monitor.MonitorRepository;
import com.apisentinel.monitoring.CheckStatus;
import com.apisentinel.monitoring.MonitoringResultRepository;
import com.apisentinel.user.UserRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardStatsService {
    private final UserRepository users;
    private final MonitorRepository monitors;
    private final IncidentRepository incidents;
    private final MonitoringResultRepository results;
    public DashboardStatsService(UserRepository users, MonitorRepository monitors,
            IncidentRepository incidents, MonitoringResultRepository results) {
        this.users = users; this.monitors = monitors; this.incidents = incidents; this.results = results;
    }

    @Transactional(readOnly = true)
    public DashboardStats get(String email) {
        UUID userId = users.findByEmail(email).map(user -> user.getId())
                .orElseThrow(() -> new ApiException.NotFound("User not found."));
        return new DashboardStats(monitors.countByUserId(userId), monitors.countByUserIdAndEnabledTrue(userId),
                results.countCurrentStatusForUser(userId, CheckStatus.UP.name()),
                results.countCurrentStatusForUser(userId, CheckStatus.DOWN.name()),
                incidents.countByMonitor_User_Id(userId),
                incidents.countByMonitor_User_IdAndStatus(userId, IncidentStatus.OPEN),
                incidents.countByMonitor_User_IdAndStatus(userId, IncidentStatus.RESOLVED));
    }
}
