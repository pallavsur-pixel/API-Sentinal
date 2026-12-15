package com.apisentinel.monitoring;

import com.apisentinel.monitor.Monitor;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class MonitoringEngine {
    private static final Logger log = LoggerFactory.getLogger(MonitoringEngine.class);
    private final HttpMonitoringClient client;
    private final MonitoringResultService resultService;
    private final Clock clock;
    public MonitoringEngine(HttpMonitoringClient client, MonitoringResultService resultService, Clock monitoringClock) {
        this.client = client; this.resultService = resultService; this.clock = monitoringClock;
    }

    public void checkAndRecord(Monitor monitor) {
        MonitoringOutcome outcome;
        try { outcome = client.check(monitor); }
        catch (Exception ex) {
            log.warn("Monitor check failed before receiving an outcome for monitor {}", monitor.getId());
            outcome = new MonitoringOutcome(clock.instant(), null, 0, CheckStatus.DOWN,
                    ErrorType.REQUEST_FAILURE, "The monitoring request could not be completed.");
        }
        resultService.record(monitor, outcome);
    }
}
