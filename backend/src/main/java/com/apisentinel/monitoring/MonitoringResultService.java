package com.apisentinel.monitoring;

import com.apisentinel.common.ApiException;
import com.apisentinel.monitor.Monitor;
import com.apisentinel.monitor.MonitorRepository;
import com.apisentinel.incident.IncidentLifecycleService;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MonitoringResultService {
    private final MonitoringResultRepository results;
    private final MonitorRepository monitors;
    private final IncidentLifecycleService incidents;
    public MonitoringResultService(MonitoringResultRepository results, MonitorRepository monitors, IncidentLifecycleService incidents) {
        this.results = results; this.monitors = monitors; this.incidents = incidents;
    }

    @Transactional
    public MonitoringResultResponse record(Monitor monitor, MonitoringOutcome outcome) {
        Monitor managedMonitor = monitors.findByIdForUpdate(monitor.getId())
                .orElseThrow(() -> new ApiException.NotFound("Monitor no longer exists."));
        MonitoringResult previous = results.findFirstByMonitorIdOrderByCheckedAtDesc(managedMonitor.getId()).orElse(null);
        var result = new MonitoringResult(managedMonitor, outcome.checkedAt(), outcome.httpStatusCode(), outcome.responseTimeMs(),
                outcome.status(), outcome.errorType(), safeDiagnostic(outcome.errorMessage()));
        var saved = results.save(result);
        // A slower, older check may finish after a newer one on another app instance.
        if (previous == null || !outcome.checkedAt().isBefore(previous.getCheckedAt())) incidents.applyCheck(managedMonitor, outcome);
        return MonitoringResultResponse.from(saved);
    }
    @Transactional(readOnly = true)
    public MonitoringResultResponse latest(String email, UUID monitorId) {
        requireOwnership(email, monitorId);
        return results.findFirstByMonitorIdOrderByCheckedAtDesc(monitorId).map(MonitoringResultResponse::from)
                .orElseThrow(() -> new ApiException.NotFound("Monitoring history not found."));
    }
    @Transactional(readOnly = true)
    public List<MonitoringResultResponse> recent(String email, UUID monitorId, int limit, CheckStatus status) {
        requireOwnership(email, monitorId);
        var page = PageRequest.of(0, limit, Sort.unsorted());
        Page<MonitoringResult> rows = status == null
                ? results.findAllByMonitorIdOrderByCheckedAtDesc(monitorId, page)
                : results.findAllByMonitorIdAndStatusOrderByCheckedAtDesc(monitorId, status, page);
        return rows.getContent().stream().map(MonitoringResultResponse::from).toList();
    }
    @Transactional(readOnly = true)
    public MonitoringHistoryPage history(String email, UUID monitorId, int page, int size, CheckStatus status) {
        requireOwnership(email, monitorId);
        var pageable = PageRequest.of(page, size, Sort.unsorted());
        Page<MonitoringResult> resultsPage = status == null
                ? results.findAllByMonitorIdOrderByCheckedAtDesc(monitorId, pageable)
                : results.findAllByMonitorIdAndStatusOrderByCheckedAtDesc(monitorId, status, pageable);
        return new MonitoringHistoryPage(resultsPage.getContent().stream().map(MonitoringResultResponse::from).toList(),
                resultsPage.getNumber(), resultsPage.getSize(), resultsPage.getTotalElements(), resultsPage.getTotalPages(),
                resultsPage.isFirst(), resultsPage.isLast());
    }
    private void requireOwnership(String email, UUID monitorId) {
        if (!monitors.existsByIdAndUserEmail(monitorId, email)) throw new ApiException.NotFound("Monitor not found.");
    }
    private String safeDiagnostic(String message) {
        if (message == null) return null;
        String singleLine = message.replaceAll("[\\r\\n\\t]", " ").trim();
        return singleLine.length() <= 500 ? singleLine : singleLine.substring(0, 500);
    }
}
