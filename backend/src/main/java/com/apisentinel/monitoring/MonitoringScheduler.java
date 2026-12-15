package com.apisentinel.monitoring;

import com.apisentinel.monitor.Monitor;
import com.apisentinel.monitor.MonitorRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "monitoring.scheduler-enabled", havingValue = "true", matchIfMissing = true)
public class MonitoringScheduler {
    private static final Logger log = LoggerFactory.getLogger(MonitoringScheduler.class);
    private final MonitorRepository monitors;
    private final MonitoringEngine engine;
    private final ThreadPoolTaskExecutor executor;
    private final Clock clock;
    private final ConcurrentHashMap<UUID, ScheduleSlot> schedule = new ConcurrentHashMap<>();
    private final Set<UUID> inFlight = ConcurrentHashMap.newKeySet();

    public MonitoringScheduler(MonitorRepository monitors, MonitoringEngine engine,
            @Qualifier("monitoringTaskExecutor") ThreadPoolTaskExecutor executor, Clock monitoringClock) {
        this.monitors = monitors; this.engine = engine; this.executor = executor; this.clock = monitoringClock;
    }

    @Scheduled(fixedDelayString = "${monitoring.scheduler-poll-ms:1000}")
    public void poll() {
        java.util.List<Monitor> enabled;
        try { enabled = monitors.findAllEnabledWithExpectedStatusCodes(); }
        catch (Exception ex) { log.warn("Monitor scheduler could not load enabled monitors"); return; }
        Instant now = clock.instant();
        Set<UUID> enabledIds = new HashSet<>();
        for (Monitor monitor : enabled) {
            UUID id = monitor.getId(); enabledIds.add(id);
            ScheduleSlot slot = schedule.compute(id, (key, old) -> old == null || old.intervalSeconds != monitor.getCheckIntervalSeconds()
                    ? new ScheduleSlot(monitor.getCheckIntervalSeconds(), now) : old);
            if (now.isBefore(slot.nextCheckAt)) continue;
            if (!inFlight.add(id)) {
                slot.nextCheckAt = now.plusSeconds(slot.intervalSeconds);
                continue;
            }
            slot.nextCheckAt = now.plusSeconds(slot.intervalSeconds);
            try {
                executor.execute(() -> {
                    try { engine.checkAndRecord(monitor); }
                    catch (Exception ex) { log.warn("Monitor check could not be recorded for monitor {}", id); }
                    finally { inFlight.remove(id); }
                });
            } catch (RejectedExecutionException ex) {
                inFlight.remove(id);
                slot.nextCheckAt = now.plusMillis(1000);
                log.warn("Monitor worker queue is full; monitor {} will be retried", id);
            }
        }
        schedule.keySet().retainAll(enabledIds);
    }

    private static final class ScheduleSlot {
        private final int intervalSeconds;
        private volatile Instant nextCheckAt;
        private ScheduleSlot(int intervalSeconds, Instant nextCheckAt) { this.intervalSeconds = intervalSeconds; this.nextCheckAt = nextCheckAt; }
    }
}
