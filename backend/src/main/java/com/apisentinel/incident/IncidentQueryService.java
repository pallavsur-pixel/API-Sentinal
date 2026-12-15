package com.apisentinel.incident;

import com.apisentinel.common.ApiException;
import com.apisentinel.monitor.MonitorRepository;
import com.apisentinel.user.UserRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IncidentQueryService {
    private final IncidentRepository incidents;
    private final MonitorRepository monitors;
    private final UserRepository users;
    public IncidentQueryService(IncidentRepository incidents, MonitorRepository monitors, UserRepository users) {
        this.incidents = incidents; this.monitors = monitors; this.users = users;
    }

    @Transactional(readOnly = true)
    public IncidentPage list(String email, int page, int size, IncidentStatus status) {
        UUID userId = userId(email);
        var pageable = PageRequest.of(page, size, Sort.unsorted());
        Page<Incident> found = status == null
                ? incidents.findAllByMonitor_User_IdOrderByStartedAtDesc(userId, pageable)
                : incidents.findAllByMonitor_User_IdAndStatusOrderByStartedAtDesc(userId, status, pageable);
        return toPage(found);
    }
    @Transactional(readOnly = true)
    public IncidentResponse get(String email, UUID id) {
        UUID userId = userId(email);
        return incidents.findByIdAndMonitor_User_Id(id, userId).map(IncidentResponse::from)
                .orElseThrow(() -> new ApiException.NotFound("Incident not found."));
    }
    @Transactional(readOnly = true)
    public IncidentPage open(String email, int page, int size) {
        UUID userId = userId(email);
        return toPage(incidents.findAllByMonitor_User_IdAndStatusOrderByStartedAtDesc(userId, IncidentStatus.OPEN,
                PageRequest.of(page, size, Sort.unsorted())));
    }
    @Transactional(readOnly = true)
    public List<IncidentResponse> recent(String email, int limit, IncidentStatus status) {
        UUID userId = userId(email);
        var pageable = PageRequest.of(0, limit, Sort.unsorted());
        Page<Incident> found = status == null
                ? incidents.findAllByMonitor_User_IdOrderByStartedAtDesc(userId, pageable)
                : incidents.findAllByMonitor_User_IdAndStatusOrderByStartedAtDesc(userId, status, pageable);
        return found.getContent().stream().map(IncidentResponse::from).toList();
    }
    @Transactional(readOnly = true)
    public IncidentPage forMonitor(String email, UUID monitorId, int page, int size, IncidentStatus status) {
        UUID userId = userId(email);
        if (!monitors.existsByIdAndUserId(monitorId, userId)) throw new ApiException.NotFound("Monitor not found.");
        var pageable = PageRequest.of(page, size, Sort.unsorted());
        Page<Incident> found = status == null
                ? incidents.findAllByMonitor_IdAndMonitor_User_IdOrderByStartedAtDesc(monitorId, userId, pageable)
                : incidents.findAllByMonitor_IdAndMonitor_User_IdAndStatusOrderByStartedAtDesc(monitorId, userId, status, pageable);
        return toPage(found);
    }
    private UUID userId(String email) {
        return users.findByEmail(email).map(user -> user.getId())
                .orElseThrow(() -> new ApiException.NotFound("User not found."));
    }
    private IncidentPage toPage(Page<Incident> found) {
        return new IncidentPage(found.getContent().stream().map(IncidentResponse::from).toList(), found.getNumber(),
                found.getSize(), found.getTotalElements(), found.getTotalPages(), found.isFirst(), found.isLast());
    }
}
