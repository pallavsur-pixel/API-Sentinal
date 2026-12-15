package com.apisentinel.monitoring;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.apisentinel.monitor.HttpMethod;
import com.apisentinel.monitor.Monitor;
import com.apisentinel.monitor.MonitorRepository;
import com.apisentinel.user.User;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;

class MonitoringSchedulerTest {
    private ThreadPoolTaskExecutor executor;

    @AfterEach void stopExecutor() { if (executor != null) executor.shutdown(); }

    @Test void disabledMonitorsAreNotScheduled() {
        MonitorRepository repository = mock(MonitorRepository.class);
        MonitoringEngine engine = mock(MonitoringEngine.class);
        when(repository.findAllEnabledWithExpectedStatusCodes()).thenReturn(List.of());
        scheduler(repository, engine, Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneId.of("UTC"))).poll();
        verify(repository).findAllEnabledWithExpectedStatusCodes();
        verifyNoInteractions(engine);
    }

    @Test void aFailureForOneMonitorDoesNotStopTheOtherMonitor() throws Exception {
        Monitor first = monitor(); Monitor second = monitor();
        assignId(first); assignId(second);
        MonitorRepository repository = mock(MonitorRepository.class);
        MonitoringEngine engine = mock(MonitoringEngine.class);
        CountDownLatch secondCompleted = new CountDownLatch(1);
        when(repository.findAllEnabledWithExpectedStatusCodes()).thenReturn(List.of(first, second));
        doThrow(new IllegalStateException("internal exception details" )).when(engine).checkAndRecord(first);
        doAnswer(invocation -> { secondCompleted.countDown(); return null; }).when(engine).checkAndRecord(second);
        scheduler(repository, engine, Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneId.of("UTC"))).poll();
        assertTrue(secondCompleted.await(2, TimeUnit.SECONDS));
        verify(engine).checkAndRecord(first); verify(engine).checkAndRecord(second);
    }

    @Test void respectsIntervalAndPreventsOverlappingChecksForTheSameMonitor() throws Exception {
        Monitor monitor = monitor(); assignId(monitor);
        MonitorRepository repository = mock(MonitorRepository.class);
        MonitoringEngine engine = mock(MonitoringEngine.class);
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        CountDownLatch firstStarted = new CountDownLatch(1);
        CountDownLatch firstFinished = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch secondStarted = new CountDownLatch(1);
        AtomicInteger calls = new AtomicInteger();
        when(repository.findAllEnabledWithExpectedStatusCodes()).thenReturn(List.of(monitor));
        doAnswer(invocation -> {
            if (calls.incrementAndGet() == 1) {
                firstStarted.countDown();
                try { releaseFirst.await(2, TimeUnit.SECONDS); } finally { firstFinished.countDown(); }
            } else secondStarted.countDown();
            return null;
        }).when(engine).checkAndRecord(monitor);
        MonitoringScheduler scheduler = scheduler(repository, engine, clock);
        scheduler.poll();
        assertTrue(firstStarted.await(2, TimeUnit.SECONDS));

        clock.advanceSeconds(29); scheduler.poll();
        verify(engine, times(1)).checkAndRecord(monitor);
        clock.advanceSeconds(1); scheduler.poll();
        verify(engine, times(1)).checkAndRecord(monitor); // Previous run still owns this monitor's lock.

        releaseFirst.countDown();
        assertTrue(firstFinished.await(2, TimeUnit.SECONDS));
        clock.advanceSeconds(30); scheduler.poll();
        assertTrue(secondStarted.await(2, TimeUnit.SECONDS));
        verify(engine, times(2)).checkAndRecord(monitor);
    }

    private MonitoringScheduler scheduler(MonitorRepository repository, MonitoringEngine engine, Clock clock) {
        executor = new ThreadPoolTaskExecutor(); executor.setCorePoolSize(2); executor.setMaxPoolSize(2);
        executor.setQueueCapacity(10); executor.setThreadNamePrefix("scheduler-test-"); executor.initialize();
        return new MonitoringScheduler(repository, engine, executor, clock);
    }
    private Monitor monitor() {
        return new Monitor("test", "https://example.com", HttpMethod.GET, 30, 1000, Set.of(200), 500, new User("Test", "test@example.com", "unused-hash"));
    }
    private void assignId(Monitor monitor) { ReflectionTestUtils.setField(monitor, "id", UUID.randomUUID()); }

    private static final class MutableClock extends Clock {
        private Instant instant;
        private MutableClock(Instant instant) { this.instant = instant; }
        void advanceSeconds(long seconds) { instant = instant.plusSeconds(seconds); }
        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return instant; }
    }
}
