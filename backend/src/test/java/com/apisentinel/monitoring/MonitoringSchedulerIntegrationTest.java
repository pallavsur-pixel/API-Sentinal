package com.apisentinel.monitoring;

import static org.junit.jupiter.api.Assertions.*;
import com.apisentinel.monitor.HttpMethod;
import com.apisentinel.monitor.Monitor;
import com.apisentinel.monitor.MonitorRepository;
import com.apisentinel.incident.IncidentRepository;
import com.apisentinel.user.User;
import com.apisentinel.user.UserRepository;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "monitoring.scheduler-enabled=true", "monitoring.scheduler-poll-ms=50",
        "spring.datasource.url=jdbc:h2:mem:scheduler-engine;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE"})
@ActiveProfiles("test")
@Import(MonitoringSchedulerIntegrationTest.TestResolverConfiguration.class)
class MonitoringSchedulerIntegrationTest {
    private static HttpServer server;
    private static int targetPort;
    private static final AtomicInteger targetStatus = new AtomicInteger(200);

    @Autowired UserRepository users;
    @Autowired MonitorRepository monitors;
    @Autowired MonitoringResultRepository results;
    @Autowired IncidentRepository incidents;

    @BeforeAll static void startLocalEndpoint() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        server.createContext("/health", exchange -> {
            int status = targetStatus.get();
            byte[] body = (status == 200 ? "healthy" : "failed").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        server.start(); targetPort = server.getAddress().getPort();
    }
    @AfterAll static void stopLocalEndpoint() { if (server != null) server.stop(0); }

    @Test void enabledMonitorIsCheckedAutomaticallyAndDisabledMonitorStopsBeingChecked() {
        User user = users.saveAndFlush(new User("Scheduler test", "scheduler@example.com", "test-only-hash"));
        Monitor monitor = monitors.saveAndFlush(new Monitor("Local health", "http://scheduler.test:" + targetPort + "/health",
                HttpMethod.GET, 30, 2000, Set.of(200), 1500, user));

        Awaitility.await().atMost(8, TimeUnit.SECONDS).pollInterval(50, TimeUnit.MILLISECONDS)
                .untilAsserted(() -> assertTrue(results.count() > 0));
        MonitoringResult latest = results.findFirstByMonitorIdOrderByCheckedAtDesc(monitor.getId()).orElseThrow();
        assertEquals(CheckStatus.UP, latest.getStatus());
        assertEquals(200, latest.getHttpStatusCode());
        long checkCount = results.count();

        monitor.setEnabled(false); monitors.saveAndFlush(monitor);
        targetStatus.set(500);
        try { Thread.sleep(350); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); fail("Test interrupted"); }
        assertEquals(checkCount, results.count());
        assertEquals(0, incidents.count());
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestResolverConfiguration {
        @Bean @Primary TargetAddressResolver localOnlyResolver() {
            return uri -> new TargetAddressResolver.PinnedAddresses(uri.getHost(),
                    new InetAddress[]{InetAddress.getByName("127.0.0.1")});
        }
    }
}
