package com.helmifr.library.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Counts events per key (a network address, an account) over the last hour and says when a key
 * has reached its limit. In memory and bounded: the least recently used keys are forgotten first.
 */
public class HourlyCounter {

    private static final Duration WINDOW = Duration.ofHours(1);
    private static final int MAX_TRACKED = 10_000;

    private final Clock clock;
    private final int maxPerHour;
    private final Map<String, Deque<Instant>> events = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Deque<Instant>> eldest) {
            return size() > MAX_TRACKED;
        }
    };

    public HourlyCounter(Clock clock, int maxPerHour) {
        this.clock = clock;
        this.maxPerHour = maxPerHour;
    }

    public synchronized boolean isBlocked(String key) {
        Deque<Instant> recent = recent(key);
        return recent != null && recent.size() >= maxPerHour;
    }

    public synchronized void record(String key) {
        events.computeIfAbsent(key, k -> new ArrayDeque<>()).addLast(clock.instant());
    }

    /**
     * Checks the limit and counts the event in one step: true (and counted) while the key is under
     * its limit, false (and not counted) once it has reached it. Use this instead of isBlocked
     * followed by record, which lets simultaneous requests all pass the check before any is counted.
     */
    public synchronized boolean tryAcquire(String key) {
        if (isBlocked(key)) {
            return false;
        }
        record(key);
        return true;
    }

    /** Gives back the most recent event of this key (one counted by tryAcquire that did not happen). */
    public synchronized void release(String key) {
        Deque<Instant> times = events.get(key);
        if (times != null) {
            times.pollLast();
        }
    }

    private Deque<Instant> recent(String key) {
        Deque<Instant> times = events.get(key);
        if (times == null) {
            return null;
        }
        Instant cutoff = clock.instant().minus(WINDOW);
        for (Iterator<Instant> it = times.iterator(); it.hasNext(); ) {
            if (it.next().isBefore(cutoff)) {
                it.remove();
            }
        }
        return times;
    }
}
