package com.apisentinel.incident;

import com.apisentinel.monitor.Monitor;
import com.apisentinel.monitoring.CheckStatus;
import com.apisentinel.monitoring.MonitoringOutcome;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IncidentLifecycleService {
    private final IncidentRepository incidents;
    public IncidentLifecycleService(IncidentRepository incidents) { this.incidents = incidents; }

    @Transactional(propagation = Propagation.MANDATORY)
    public void applyCheck(Monitor monitor, MonitoringOutcome outcome) {
        var open = incidents.findFirstByMonitor_IdAndStatus(monitor.getId(), IncidentStatus.OPEN);
        if (outcome.status() == CheckStatus.DOWN) {
            if (open.isEmpty()) {
                String reason = outcome.errorMessage() == null || outcome.errorMessage().isBlank()
                        ? "The monitor health check failed." : outcome.errorMessage();
                incidents.save(new Incident(monitor, outcome.checkedAt(), reason));
            }
            return;
        }
        if (open.isPresent()) open.get().resolve(outcome.checkedAt());
    }
}
