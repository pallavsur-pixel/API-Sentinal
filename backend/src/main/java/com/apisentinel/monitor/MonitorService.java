package com.apisentinel.monitor;

import com.apisentinel.common.ApiException;
import com.apisentinel.monitor.dto.MonitorRequest;
import com.apisentinel.monitor.dto.MonitorResponse;
import com.apisentinel.user.UserRepository;
import java.net.InetAddress;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MonitorService {
    private final MonitorRepository monitors;
    private final UserRepository users;
    public MonitorService(MonitorRepository monitors, UserRepository users) { this.monitors = monitors; this.users = users; }

    @Transactional
    public MonitorResponse create(String email, MonitorRequest request) {
        var user = users.findByEmail(email).orElseThrow(() -> new ApiException.NotFound("User not found."));
        validateUrl(request.url());
        return MonitorResponse.from(monitors.save(new Monitor(request.name().trim(), request.url().trim(), request.httpMethod(),
                request.checkIntervalSeconds(), request.timeoutMs(), request.expectedStatusCodes(), request.responseTimeThresholdMs(), user)));
    }
    @Transactional(readOnly = true)
    public List<MonitorResponse> list(String email) {
        var user = users.findByEmail(email).orElseThrow(() -> new ApiException.NotFound("User not found."));
        return monitors.findAllByUserIdOrderByCreatedAtDesc(user.getId()).stream().map(MonitorResponse::from).toList();
    }
    @Transactional(readOnly = true)
    public MonitorResponse get(String email, UUID id) { return MonitorResponse.from(owned(email, id)); }
    @Transactional
    public MonitorResponse update(String email, UUID id, MonitorRequest request) {
        validateUrl(request.url());
        Monitor monitor = owned(email, id);
        monitor.update(request.name().trim(), request.url().trim(), request.httpMethod(), request.checkIntervalSeconds(), request.timeoutMs(), request.expectedStatusCodes(), request.responseTimeThresholdMs());
        return MonitorResponse.from(monitor);
    }
    @Transactional
    public void delete(String email, UUID id) { monitors.delete(owned(email, id)); }
    @Transactional
    public MonitorResponse setEnabled(String email, UUID id, boolean enabled) {
        Monitor monitor = owned(email, id); monitor.setEnabled(enabled); return MonitorResponse.from(monitor);
    }
    private Monitor owned(String email, UUID id) {
        var user = users.findByEmail(email).orElseThrow(() -> new ApiException.NotFound("Monitor not found."));
        return monitors.findByIdAndUserId(id, user.getId()).orElseThrow(() -> new ApiException.NotFound("Monitor not found."));
    }

    private void validateUrl(String value) {
        try {
            URI uri = URI.create(value.trim());
            String scheme = uri.getScheme(); String host = uri.getHost();
            if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https")) || host == null || uri.getUserInfo() != null)
                throw new IllegalArgumentException();
            String h = host.toLowerCase();
            if (h.equals("localhost") || h.endsWith(".localhost") || h.endsWith(".local") || h.equals("metadata.google.internal") || isPrivateLiteral(h))
                throw new ApiException.Invalid("URL host must be a public HTTP or HTTPS address.");
        } catch (ApiException.Invalid ex) { throw ex; }
        catch (RuntimeException ex) { throw new ApiException.Invalid("URL must be a valid HTTP or HTTPS address."); }
    }
    private boolean isPrivateLiteral(String host) {
        if (!(host.matches("[0-9.]+") || host.contains(":"))) return false;
        try {
            InetAddress address = InetAddress.getByName(host);
            return address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress() || address.isSiteLocalAddress() || address.isMulticastAddress();
        } catch (Exception ex) { return true; }
    }
}
