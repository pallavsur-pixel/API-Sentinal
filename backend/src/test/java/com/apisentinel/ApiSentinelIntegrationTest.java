package com.apisentinel;

import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.apisentinel.monitor.MonitorRepository;
import com.apisentinel.monitoring.CheckStatus;
import com.apisentinel.monitoring.ErrorType;
import com.apisentinel.monitoring.MonitoringOutcome;
import com.apisentinel.monitoring.MonitoringResultService;
import com.apisentinel.monitoring.MonitoringResultRepository;
import com.apisentinel.incident.Incident;
import com.apisentinel.incident.IncidentRepository;
import com.apisentinel.incident.IncidentStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT) @AutoConfigureMockMvc @ActiveProfiles("test")
class ApiSentinelIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MonitorRepository monitors;
    @Autowired MonitoringResultService monitoringResults;
    @Autowired IncidentRepository incidents;
    @Autowired MonitoringResultRepository resultRepository;

    private String register(String name, String email) throws Exception {
        String body = json.writeValueAsString(Map.of("name", name, "email", email, "password", "a-strong-password"));
        String response = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.accessToken", not(emptyString()))).andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("accessToken").asText();
    }
    private String monitor(String name, String url) throws Exception {
        return json.writeValueAsString(Map.of("name", name, "url", url, "httpMethod", "GET", "checkIntervalSeconds", 60,
                "timeoutMs", 3000, "expectedStatusCodes", new int[]{200, 204}, "responseTimeThresholdMs", 2000));
    }
    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder authorized(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req, String token) {
        return req.header("Authorization", "Bearer " + token);
    }

    @Test void registrationLoginAndJwtAuthenticationWork() throws Exception {
        String token = register("A User", "a@example.com");
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("email", "a@example.com", "password", "a-strong-password"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken", not(emptyString())));
        mvc.perform(authorized(get("/api/v1/monitors"), token)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/v1/monitors")).andExpect(status().isUnauthorized());
    }
    @Test void registrationWorksThroughSameOriginFrontendProxyWithoutConfiguredCorsOrigins() throws Exception {
        String body = json.writeValueAsString(Map.of("name", "Proxy User", "email", "proxy@example.com", "password", "a-strong-password"));
        mvc.perform(post("/api/v1/auth/register").header("Origin", "http://localhost:5173")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
    }
    @Test void duplicateRegistrationAndInvalidCredentialsAreRejected() throws Exception {
        register("A User", "duplicate@example.com");
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("name", "Again", "email", "duplicate@example.com", "password", "a-strong-password"))))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("email", "duplicate@example.com", "password", "wrong-password"))))
                .andExpect(status().isUnauthorized());
    }
    @Test void monitorCrudAndOwnershipAreEnforced() throws Exception {
        String ownerToken = register("Owner", "owner@example.com");
        String otherToken = register("Other", "other@example.com");
        String body = monitor("Site", "https://example.com/health");
        String response = mvc.perform(authorized(post("/api/v1/monitors"), ownerToken).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Site"))
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(response).get("id").asText();
        mvc.perform(authorized(get("/api/v1/monitors"), ownerToken)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(authorized(get("/api/v1/monitors/" + id), otherToken)).andExpect(status().isNotFound());
        mvc.perform(authorized(put("/api/v1/monitors/" + id), ownerToken).contentType(MediaType.APPLICATION_JSON).content(monitor("Updated", "https://example.com/status")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Updated"));
        mvc.perform(authorized(patch("/api/v1/monitors/" + id + "/enabled"), ownerToken).contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(authorized(delete("/api/v1/monitors/" + id), ownerToken)).andExpect(status().isNoContent());
    }
    @Test void invalidMonitorConfigurationIsRejected() throws Exception {
        String token = register("Validator", "validator@example.com");
        mvc.perform(authorized(post("/api/v1/monitors"), token).contentType(MediaType.APPLICATION_JSON).content(monitor("Bad interval", "https://example.com").replace("60", "1")))
                .andExpect(status().isBadRequest());
        mvc.perform(authorized(post("/api/v1/monitors"), token).contentType(MediaType.APPLICATION_JSON).content(monitor("Local", "http://127.0.0.1/admin")))
                .andExpect(status().isBadRequest());
    }

    @Test void monitoringHistoryIsFilteredPaginatedAndOwnedByTheMonitorUser() throws Exception {
        String ownerToken = register("History owner", "history-owner@example.com");
        String otherToken = register("History other", "history-other@example.com");
        String response = mvc.perform(authorized(post("/api/v1/monitors"), ownerToken).contentType(MediaType.APPLICATION_JSON)
                        .content(monitor("History monitor", "https://example.com/health")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = json.readTree(response).get("id").asText();
        var monitor = monitors.findById(java.util.UUID.fromString(id)).orElseThrow();
        monitoringResults.record(monitor, new MonitoringOutcome(Instant.now().minusSeconds(30), 500, 20,
                CheckStatus.DOWN, ErrorType.UNEXPECTED_STATUS, "HTTP 500 was not expected."));
        monitoringResults.record(monitor, new MonitoringOutcome(Instant.now(), 200, 15, CheckStatus.UP, null, null));

        mvc.perform(authorized(get("/api/v1/monitors/" + id + "/results/latest"), ownerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(authorized(get("/api/v1/monitors/" + id + "/results/recent?status=DOWN&limit=5"), ownerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].httpStatusCode").value(500));
        mvc.perform(authorized(get("/api/v1/monitors/" + id + "/results?page=0&size=1"), ownerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(authorized(get("/api/v1/monitors/" + id + "/results/latest"), otherToken)).andExpect(status().isNotFound());
    }

    @Test void incidentsOpenOnceResolveOncePreserveReasonAndStayIndependentPerMonitor() throws Exception {
        String ownerToken = register("Incident owner", "incident-owner@example.com");
        String otherToken = register("Incident other", "incident-other@example.com");
        java.util.UUID monitorId = createMonitor(ownerToken, "Flaky service");
        java.util.UUID otherMonitorId = createMonitor(ownerToken, "Other service");
        var monitor = monitors.findById(monitorId).orElseThrow();
        var otherMonitor = monitors.findById(otherMonitorId).orElseThrow();
        Instant start = Instant.parse("2026-01-01T00:00:00Z");

        monitoringResults.record(monitor, new MonitoringOutcome(start.minusSeconds(30), 200, 12, CheckStatus.UP, null, null));
        monitoringResults.record(monitor, new MonitoringOutcome(start, 500, 20, CheckStatus.DOWN, ErrorType.UNEXPECTED_STATUS, "HTTP 500 was not expected."));
        monitoringResults.record(monitor, new MonitoringOutcome(start.plusSeconds(10), 500, 18, CheckStatus.DOWN, ErrorType.UNEXPECTED_STATUS, "later diagnostic"));
        monitoringResults.record(monitor, new MonitoringOutcome(start.plusSeconds(20), 500, 19, CheckStatus.DOWN, ErrorType.UNEXPECTED_STATUS, "later diagnostic"));
        monitoringResults.record(otherMonitor, new MonitoringOutcome(start.plusSeconds(5), null, 40, CheckStatus.DOWN, ErrorType.CONNECTION_FAILURE, "A connection to the endpoint could not be established."));

        assertEquals(1, incidents.countByMonitor_Id(monitorId));
        assertEquals(1, incidents.countByMonitor_Id(otherMonitorId));
        Incident open = incidents.findFirstByMonitor_IdAndStatus(monitorId, IncidentStatus.OPEN).orElseThrow();
        assertEquals(start, open.getStartedAt());
        assertEquals("HTTP 500 was not expected.", open.getFailureReason());

        Instant recovery = start.plusSeconds(60);
        monitoringResults.record(monitor, new MonitoringOutcome(recovery, 200, 15, CheckStatus.UP, null, null));
        Incident resolved = incidents.findFirstByMonitor_IdAndStatus(monitorId, IncidentStatus.RESOLVED).orElseThrow();
        monitoringResults.record(monitor, new MonitoringOutcome(recovery.plusSeconds(30), 200, 14, CheckStatus.UP, null, null));
        assertEquals(recovery, resolved.getResolvedAt());
        assertEquals(60_000L, resolved.getDurationMs());
        assertEquals("HTTP 500 was not expected.", resolved.getFailureReason());
        assertTrue(incidents.findFirstByMonitor_IdAndStatus(otherMonitorId, IncidentStatus.OPEN).isPresent());

        String incidentId = resolved.getId().toString();
        mvc.perform(authorized(get("/api/v1/incidents"), ownerToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
        mvc.perform(authorized(get("/api/v1/incidents/open"), ownerToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));
        mvc.perform(authorized(get("/api/v1/incidents/recent?limit=5&status=RESOLVED"), ownerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(authorized(get("/api/v1/incidents/" + incidentId), ownerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.durationMs").value(60000));
        mvc.perform(authorized(get("/api/v1/monitors/" + monitorId + "/incidents?status=RESOLVED"), ownerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)));
        mvc.perform(authorized(get("/api/v1/incidents/" + incidentId), otherToken)).andExpect(status().isNotFound());
        mvc.perform(authorized(get("/api/v1/monitors/" + monitorId + "/incidents"), otherToken)).andExpect(status().isNotFound());
    }

    @Test void dashboardStatsUseTheLoggedInUsersCurrentMonitorAndIncidentRecords() throws Exception {
        String token = register("Stats owner", "stats-owner@example.com");
        java.util.UUID upId = createMonitor(token, "Healthy service");
        java.util.UUID downId = createMonitor(token, "Failed service");
        java.util.UUID disabledId = createMonitor(token, "Disabled service");
        var upMonitor = monitors.findById(upId).orElseThrow();
        var downMonitor = monitors.findById(downId).orElseThrow();
        var disabledMonitor = monitors.findById(disabledId).orElseThrow();
        disabledMonitor.setEnabled(false); monitors.saveAndFlush(disabledMonitor);
        monitoringResults.record(upMonitor, new MonitoringOutcome(Instant.now().minusSeconds(10), 200, 10, CheckStatus.UP, null, null));
        monitoringResults.record(downMonitor, new MonitoringOutcome(Instant.now(), 503, 20, CheckStatus.DOWN,
                ErrorType.UNEXPECTED_STATUS, "HTTP 503 was not an expected status."));

        mvc.perform(authorized(get("/api/v1/dashboard/stats"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMonitors").value(3))
                .andExpect(jsonPath("$.activeMonitors").value(2))
                .andExpect(jsonPath("$.currentlyUpMonitors").value(1))
                .andExpect(jsonPath("$.currentlyDownMonitors").value(1))
                .andExpect(jsonPath("$.totalIncidents").value(1))
                .andExpect(jsonPath("$.openIncidents").value(1))
                .andExpect(jsonPath("$.resolvedIncidents").value(0));
    }

    @Test void concurrentFailuresStillLeaveExactlyOneOpenIncident() throws Exception {
        String token = register("Concurrent owner", "concurrent-owner@example.com");
        java.util.UUID monitorId = createMonitor(token, "Concurrent failure monitor");
        var monitor = monitors.findById(monitorId).orElseThrow();
        var pool = Executors.newFixedThreadPool(6);
        var start = new CountDownLatch(1);
        var tasks = new ArrayList<java.util.concurrent.Future<?>>();
        try {
            for (int i = 0; i < 6; i++) {
                final int offset = i;
                tasks.add(pool.submit(() -> {
                    start.await();
                    monitoringResults.record(monitor, new MonitoringOutcome(Instant.parse("2026-02-01T00:00:00Z").plusMillis(offset),
                            500, 25, CheckStatus.DOWN, ErrorType.UNEXPECTED_STATUS, "HTTP 500 was not expected."));
                    return null;
                }));
            }
            start.countDown();
            for (var task : tasks) task.get(10, TimeUnit.SECONDS);
        } finally { pool.shutdownNow(); }
        assertEquals(1, incidents.countByMonitor_Id(monitorId));
        assertEquals(1, incidents.countByMonitor_IdAndStatus(monitorId, IncidentStatus.OPEN));
        assertEquals(6, monitoringResultCount(monitorId));
    }

    private long monitoringResultCount(java.util.UUID monitorId) {
        return resultRepository.findAllByMonitorIdOrderByCheckedAtDesc(monitorId, org.springframework.data.domain.PageRequest.of(0, 20)).getTotalElements();
    }

    private java.util.UUID createMonitor(String token, String name) throws Exception {
        String response = mvc.perform(authorized(post("/api/v1/monitors"), token).contentType(MediaType.APPLICATION_JSON)
                        .content(monitor(name, "https://example.com/health")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return java.util.UUID.fromString(json.readTree(response).get("id").asText());
    }
}
