package io.audita.infrastructure.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Centralized application metrics for the change-request domain.
 * Counters track lifecycle transitions; timers track latency of key operations.
 */
@Service
public class CrMetricsService {

    private final MeterRegistry meterRegistry;
    private final ConcurrentMap<String, Counter> counters = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, Timer> timers = new ConcurrentHashMap<>();

    public CrMetricsService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public void increment(String name) {
        counter(name).increment();
    }

    public void increment(String name, String tagKey, String tagValue) {
        Counter c = meterRegistry.counter(name, tagKey, tagValue);
        c.increment();
    }

    public Timer timer(String name) {
        return timers.computeIfAbsent(name, n -> Timer.builder(n).register(meterRegistry));
    }

    private Counter counter(String name) {
        return counters.computeIfAbsent(name, n -> Counter.builder(n).register(meterRegistry));
    }
}