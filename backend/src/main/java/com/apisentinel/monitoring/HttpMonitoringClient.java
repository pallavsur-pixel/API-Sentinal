package com.apisentinel.monitoring;

import com.apisentinel.monitor.Monitor;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpTimeoutException;
import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.SSLException;
import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.util.Timeout;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

@Component
public class HttpMonitoringClient {
    private static final int MAX_BODY_BYTES = 16 * 1024;
    private final TargetAddressResolver targetResolver;
    private final ExecutorService requestExecutor;
    private final Clock clock;

    public HttpMonitoringClient(TargetAddressResolver targetResolver,
            @Qualifier("monitoringHttpExecutor") ExecutorService requestExecutor, Clock monitoringClock) {
        this.targetResolver = targetResolver; this.requestExecutor = requestExecutor; this.clock = monitoringClock;
    }

    public MonitoringOutcome check(Monitor monitor) {
        URI uri;
        try { uri = URI.create(monitor.getUrl()); }
        catch (RuntimeException ex) { return down(clock.instant(), 0, ErrorType.UNSAFE_TARGET, "The monitor URL is invalid."); }

        AtomicReference<RequestTiming> timing = new AtomicReference<>();
        Future<TransportResponse> request;
        try {
            request = requestExecutor.submit(() -> {
                RequestTiming started = new RequestTiming(clock.instant(), System.nanoTime());
                timing.set(started);
                int statusCode = send(uri, monitor.getTimeoutMs());
                return new TransportResponse(statusCode, started.checkedAt(), elapsed(started.startedNanos()));
            });
        } catch (RejectedExecutionException ex) {
            return down(clock.instant(), 0, ErrorType.CLIENT_CAPACITY, "Monitoring request capacity is temporarily full.");
        }

        TransportResponse response;
        try {
            response = request.get(monitor.getTimeoutMs(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException ex) {
            request.cancel(true);
            RequestTiming started = timing.get();
            if (started == null) return down(clock.instant(), 0, ErrorType.CLIENT_CAPACITY, "The monitoring worker queue exceeded its time limit.");
            return down(started.checkedAt(), elapsed(started.startedNanos()), ErrorType.TIMEOUT, "The endpoint did not respond before the timeout.");
        } catch (InterruptedException ex) {
            request.cancel(true); Thread.currentThread().interrupt();
            RequestTiming started = timing.get();
            return down(started == null ? clock.instant() : started.checkedAt(), started == null ? 0 : elapsed(started.startedNanos()),
                    ErrorType.TIMEOUT, "The monitoring request was interrupted.");
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause();
            ErrorType type = errorType(cause);
            RequestTiming started = timing.get();
            return down(started == null ? clock.instant() : started.checkedAt(), started == null ? 0 : elapsed(started.startedNanos()), type, safeMessage(type));
        }

        if (!monitor.getExpectedStatusCodes().contains(response.statusCode()))
            return new MonitoringOutcome(response.checkedAt(), response.statusCode(), response.responseTimeMs(), CheckStatus.DOWN, ErrorType.UNEXPECTED_STATUS,
                    "HTTP " + response.statusCode() + " was not an expected status.");
        if (response.responseTimeMs() > monitor.getResponseTimeThresholdMs())
            return new MonitoringOutcome(response.checkedAt(), response.statusCode(), response.responseTimeMs(), CheckStatus.DOWN, ErrorType.RESPONSE_TIME_THRESHOLD,
                    "The endpoint exceeded its response-time threshold.");
        return new MonitoringOutcome(response.checkedAt(), response.statusCode(), response.responseTimeMs(), CheckStatus.UP, null, null);
    }

    private int send(URI uri, int timeoutMs) throws Exception {
        TargetAddressResolver.PinnedAddresses pinned = targetResolver.resolve(uri);
        DnsResolver dnsResolver = new DnsResolver() {
            @Override public java.net.InetAddress[] resolve(String host) throws UnknownHostException {
                if (!host.equalsIgnoreCase(pinned.host())) throw new UnknownHostException("Unpinned hostname");
                return pinned.addresses();
            }
            @Override public String resolveCanonicalHostname(String host) throws UnknownHostException {
                if (!host.equalsIgnoreCase(pinned.host())) throw new UnknownHostException("Unpinned hostname");
                return pinned.host();
            }
        };
        Timeout timeout = Timeout.ofMilliseconds(timeoutMs);
        var connectionConfig = org.apache.hc.client5.http.config.ConnectionConfig.custom()
                .setConnectTimeout(timeout).setSocketTimeout(timeout).build();
        PoolingHttpClientConnectionManager manager = PoolingHttpClientConnectionManagerBuilder.create()
                .setDnsResolver(dnsResolver).setDefaultConnectionConfig(connectionConfig)
                .setMaxConnTotal(1).setMaxConnPerRoute(1).build();
        RequestConfig requestConfig = RequestConfig.custom().setConnectionRequestTimeout(timeout)
                .setResponseTimeout(timeout).setRedirectsEnabled(false).build();
        try (CloseableHttpClient client = HttpClients.custom().setConnectionManager(manager)
                .setDefaultRequestConfig(requestConfig).disableRedirectHandling().disableAutomaticRetries().build()) {
            HttpGet get = new HttpGet(uri);
            get.setHeader("Accept", "*/*");
            get.setHeader("User-Agent", "API-Sentinel-Monitor/1.0");
            try (ClassicHttpResponse response = client.executeOpen(null, get, null)) {
                if (response.getEntity() != null) {
                    try (InputStream body = response.getEntity().getContent()) { body.readNBytes(MAX_BODY_BYTES); }
                }
                return response.getCode();
            }
        }
    }

    private ErrorType errorType(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current instanceof UnsafeTargetException) return ErrorType.UNSAFE_TARGET;
            if (current instanceof UnknownHostException) return ErrorType.DNS_FAILURE;
            if (current instanceof HttpTimeoutException || current instanceof java.net.SocketTimeoutException || current instanceof TimeoutException || current instanceof InterruptedException)
                return ErrorType.TIMEOUT;
            if (current instanceof SSLException) return ErrorType.TLS_FAILURE;
            if (current instanceof ConnectException || current instanceof NoRouteToHostException) return ErrorType.CONNECTION_FAILURE;
        }
        return ErrorType.REQUEST_FAILURE;
    }
    private String safeMessage(ErrorType type) {
        return switch (type) {
            case UNSAFE_TARGET -> "The destination is blocked by outbound address policy.";
            case DNS_FAILURE -> "The destination hostname could not be resolved.";
            case TIMEOUT -> "The endpoint did not respond before the timeout.";
            case CONNECTION_FAILURE -> "A connection to the endpoint could not be established.";
            case TLS_FAILURE -> "The endpoint TLS connection could not be verified.";
            default -> "The monitoring request could not be completed.";
        };
    }
    private MonitoringOutcome down(Instant startedAt, long elapsed, ErrorType type, String message) {
        return new MonitoringOutcome(startedAt, null, elapsed, CheckStatus.DOWN, type, message);
    }
    private long elapsed(long startedNanos) { return Math.max(0, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos)); }
    private record RequestTiming(Instant checkedAt, long startedNanos) { }
    private record TransportResponse(int statusCode, Instant checkedAt, long responseTimeMs) { }
}
