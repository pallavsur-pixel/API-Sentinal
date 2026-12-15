package com.apisentinel.monitoring;

import static org.junit.jupiter.api.Assertions.*;
import com.apisentinel.monitor.HttpMethod;
import com.apisentinel.monitor.Monitor;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HttpMonitoringClientTest {
    private HttpServer server;
    private ExecutorService serverExecutor;
    private ExecutorService requestExecutor;
    private HttpMonitoringClient client;
    private int port;
    private final AtomicReference<Integer> switchStatus = new AtomicReference<>(500);
    private final AtomicInteger unsafeRedirectHits = new AtomicInteger();

    @BeforeEach void startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        port = server.getAddress().getPort();
        serverExecutor = Executors.newCachedThreadPool();
        server.setExecutor(serverExecutor);
        server.createContext("/ok", exchange -> respond(exchange, 200, "ok", 0));
        server.createContext("/not-found", exchange -> respond(exchange, 404, "missing", 0));
        server.createContext("/server-error", exchange -> respond(exchange, 500, "failed", 0));
        server.createContext("/no-content", exchange -> respond(exchange, 204, "", 0));
        server.createContext("/slow", exchange -> respond(exchange, 200, "slow", 350));
        server.createContext("/switch", exchange -> respond(exchange, switchStatus.get(), "switch", 0));
        server.createContext("/redirect", exchange -> {
            exchange.getResponseHeaders().add("Location", "http://127.0.0.1:" + port + "/unsafe-target");
            respond(exchange, 302, "redirect", 0);
        });
        server.createContext("/unsafe-target", exchange -> {
            unsafeRedirectHits.incrementAndGet(); respond(exchange, 200, "unsafe", 0);
        });
        server.start();
        requestExecutor = Executors.newFixedThreadPool(4);
        client = new HttpMonitoringClient(this::pinLocalhostForTest, requestExecutor, Clock.systemUTC());
    }

    @AfterEach void stopServer() {
        if (server != null) server.stop(0);
        if (serverExecutor != null) serverExecutor.shutdownNow();
        if (requestExecutor != null) requestExecutor.shutdownNow();
    }

    @Test void recordsExpectedAndUnexpectedHttpResponsesIncluding404And500() {
        MonitoringOutcome ok = check("/ok", 1000, Set.of(200), 2000);
        assertEquals(CheckStatus.UP, ok.status()); assertEquals(200, ok.httpStatusCode()); assertNull(ok.errorType());

        MonitoringOutcome notFound = check("/not-found", 1000, Set.of(200), 2000);
        assertEquals(CheckStatus.DOWN, notFound.status()); assertEquals(404, notFound.httpStatusCode());
        assertEquals(ErrorType.UNEXPECTED_STATUS, notFound.errorType());

        MonitoringOutcome serverError = check("/server-error", 1000, Set.of(200), 2000);
        assertEquals(CheckStatus.DOWN, serverError.status()); assertEquals(500, serverError.httpStatusCode());
        assertEquals(ErrorType.UNEXPECTED_STATUS, serverError.errorType());
    }

    @Test void expectedNon200CanBeHealthyAndSlowResponsesExceedTheThreshold() {
        MonitoringOutcome noContent = check("/no-content", 1000, Set.of(204), 2000);
        assertEquals(CheckStatus.UP, noContent.status()); assertEquals(204, noContent.httpStatusCode());

        MonitoringOutcome slow = check("/slow", 1500, Set.of(200), 50);
        assertEquals(CheckStatus.DOWN, slow.status()); assertEquals(200, slow.httpStatusCode());
        assertEquals(ErrorType.RESPONSE_TIME_THRESHOLD, slow.errorType()); assertTrue(slow.responseTimeMs() >= 50);
    }

    @Test void requestTimeoutAndConnectionFailureAreRecordedWithoutHttpStatus() throws Exception {
        MonitoringOutcome timeout = check("/slow", 100, Set.of(200), 2000);
        assertEquals(CheckStatus.DOWN, timeout.status()); assertNull(timeout.httpStatusCode());
        assertEquals(ErrorType.TIMEOUT, timeout.errorType()); assertTrue(timeout.responseTimeMs() >= 80);

        int closedPort;
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) { closedPort = socket.getLocalPort(); }
        MonitoringOutcome connection = clientForClosedPort().check(monitor("http://monitor.test:" + closedPort + "/", 1000, Set.of(200), 2000));
        assertEquals(CheckStatus.DOWN, connection.status()); assertNull(connection.httpStatusCode());
        assertEquals(ErrorType.CONNECTION_FAILURE, connection.errorType());
    }

    @Test void dnsFailureIsReportedSafely() {
        var dnsFailClient = new HttpMonitoringClient(uri -> { throw new UnknownHostException("do not expose this detail"); }, requestExecutor, Clock.systemUTC());
        MonitoringOutcome result = dnsFailClient.check(monitor("http://unresolved.example/", 1000, Set.of(200), 2000));
        assertEquals(ErrorType.DNS_FAILURE, result.errorType()); assertNull(result.httpStatusCode());
        assertEquals("The destination hostname could not be resolved.", result.errorMessage());
        assertFalse(result.errorMessage().contains("do not expose"));
    }

    @Test void recoveryIsVisibleAsDownThenUpAndTheResolvedAddressIsPinned() {
        AtomicInteger resolutions = new AtomicInteger();
        var pinnedClient = new HttpMonitoringClient(uri -> { resolutions.incrementAndGet(); return pinLocalhostForTest(uri); }, requestExecutor, Clock.systemUTC());
        switchStatus.set(500);
        MonitoringOutcome failed = pinnedClient.check(monitor(url("/switch"), 1000, Set.of(200), 2000));
        switchStatus.set(200);
        MonitoringOutcome recovered = pinnedClient.check(monitor(url("/switch"), 1000, Set.of(200), 2000));
        assertEquals(CheckStatus.DOWN, failed.status()); assertEquals(CheckStatus.UP, recovered.status());
        assertEquals(2, resolutions.get());
    }

    @Test void privateDestinationsAreRejectedAndUnsafeRedirectsAreNotFollowed() throws Exception {
        var productionResolver = new PublicTargetAddressResolver();
        assertThrows(UnsafeTargetException.class, () -> productionResolver.resolve(URI.create("http://127.0.0.1/")));
        assertThrows(UnsafeTargetException.class, () -> productionResolver.resolve(URI.create("http://localhost/")));
        assertFalse(PublicTargetAddressResolver.isPublic(InetAddress.getByName("10.1.2.3")));
        assertFalse(PublicTargetAddressResolver.isPublic(InetAddress.getByName("169.254.169.254")));
        assertFalse(PublicTargetAddressResolver.isPublic(InetAddress.getByName("::1")));

        InetAddress publicIp = InetAddress.getByAddress(new byte[]{8, 8, 8, 8});
        InetAddress privateIp = InetAddress.getByAddress(new byte[]{10, 0, 0, 1});
        var reboundDns = new PublicTargetAddressResolver(host -> new InetAddress[]{publicIp, privateIp});
        assertThrows(UnsafeTargetException.class, () -> reboundDns.resolve(URI.create("https://service.example/")));

        MonitoringOutcome redirect = check("/redirect", 1000, Set.of(200), 2000);
        assertEquals(302, redirect.httpStatusCode()); assertEquals(CheckStatus.DOWN, redirect.status());
        assertEquals(0, unsafeRedirectHits.get());
    }

    private HttpMonitoringClient clientForClosedPort() {
        return new HttpMonitoringClient(uri -> new TargetAddressResolver.PinnedAddresses(uri.getHost(),
                new InetAddress[]{InetAddress.getLoopbackAddress()}), requestExecutor, Clock.systemUTC());
    }
    private TargetAddressResolver.PinnedAddresses pinLocalhostForTest(URI uri) throws UnknownHostException {
        return new TargetAddressResolver.PinnedAddresses(uri.getHost(), new InetAddress[]{InetAddress.getByName("127.0.0.1")});
    }
    private MonitoringOutcome check(String path, int timeout, Set<Integer> expected, int threshold) {
        return client.check(monitor(url(path), timeout, expected, threshold));
    }
    private String url(String path) { return "http://monitor.test:" + port + path; }
    private Monitor monitor(String url, int timeout, Set<Integer> expected, int threshold) {
        return new Monitor("test", url, HttpMethod.GET, 30, timeout, expected, threshold, null);
    }
    private void respond(com.sun.net.httpserver.HttpExchange exchange, int status, String text, long delayMs) throws IOException {
        try {
            if (delayMs > 0) Thread.sleep(delayMs);
            byte[] body = text.getBytes(StandardCharsets.UTF_8);
            if (status == 204) exchange.sendResponseHeaders(status, -1);
            else { exchange.sendResponseHeaders(status, body.length); exchange.getResponseBody().write(body); }
        } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
        finally { exchange.close(); }
    }
}
