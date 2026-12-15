package com.apisentinel.monitoring;

import java.time.Clock;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class MonitoringExecutorConfiguration {
    @Bean Clock monitoringClock() { return Clock.systemUTC(); }

    @Bean(name = "monitoringTaskExecutor")
    ThreadPoolTaskExecutor monitoringTaskExecutor(
            @Value("${monitoring.worker-threads:8}") int threads,
            @Value("${monitoring.worker-queue-capacity:500}") int queueCapacity) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(threads); executor.setMaxPoolSize(threads);
        executor.setQueueCapacity(queueCapacity); executor.setThreadNamePrefix("monitor-check-");
        executor.setWaitForTasksToCompleteOnShutdown(true); executor.setAwaitTerminationSeconds(10);
        executor.initialize(); return executor;
    }

    @Bean(name = "monitoringHttpExecutor", destroyMethod = "shutdown")
    ExecutorService monitoringHttpExecutor(
            @Value("${monitoring.http-threads:16}") int threads,
            @Value("${monitoring.http-queue-capacity:100}") int queueCapacity) {
        AtomicInteger number = new AtomicInteger();
        ThreadFactory factory = task -> { Thread thread = new Thread(task, "monitor-http-" + number.incrementAndGet()); thread.setDaemon(true); return thread; };
        return new ThreadPoolExecutor(threads, threads, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(queueCapacity), factory, new ThreadPoolExecutor.AbortPolicy());
    }
}
