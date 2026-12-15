package com.helmifr.library.security;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Slows down password guessing with two counters, both per visitor address (the real client
 * address, see server.forward-headers-strategy):
 * <ul>
 *   <li>{@value #MAX_FAILURES} failures for one username from one address lock that pair;</li>
 *   <li>{@value #MAX_FAILURES_PER_ADDRESS} failures from one address, across any usernames
 *       (password spraying), lock the address.</li>
 * </ul>
 * An IPv6 visitor is counted by their /64 network, not the single address: one home or phone line
 * usually gets a whole /64, so rotating addresses within it must not reset the counters.
 * Locks last {@code LOCKOUT}. Other visitors are never affected. In memory and bounded (least
 * recently used entries are dropped), so it is per instance and resets on restart.
 */
@Component
public class LoginAttemptLimiter {

    static final int MAX_FAILURES = 5;
    static final int MAX_FAILURES_PER_ADDRESS = 20;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final Duration LOCKOUT = Duration.ofMinutes(5);
    private static final int DEFAULT_MAX_TRACKED = 10_000;
    /** Only these characters are parsed as an address literal, so parsing can never look up a host name. */
    private static final Pattern IPV6_LITERAL = Pattern.compile("[0-9A-Fa-f:][0-9A-Fa-f:.]*(%[0-9A-Za-z._-]+)?");

    private final Clock clock;
    private final Map<String, Attempts> attempts;

    @Autowired
    public LoginAttemptLimiter(Clock clock) {
        this(clock, DEFAULT_MAX_TRACKED);
    }

    LoginAttemptLimiter(Clock clock, int maxTracked) {
        this.clock = clock;
        this.attempts = new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Attempts> eldest) {
                return size() > maxTracked;
            }
        };
    }

    public synchronized boolean isBlocked(String username, String remoteAddress) {
        Instant now = clock.instant();
        return locked(pairKey(username, remoteAddress), now) || locked(addressKey(remoteAddress), now);
    }

    public synchronized void recordFailure(String username, String remoteAddress) {
        Instant now = clock.instant();
        count(pairKey(username, remoteAddress), MAX_FAILURES, now);
        count(addressKey(remoteAddress), MAX_FAILURES_PER_ADDRESS, now);
    }

    public synchronized void recordSuccess(String username, String remoteAddress) {
        attempts.remove(pairKey(username, remoteAddress));
    }

    synchronized int trackedEntries() {
        return attempts.size();
    }

    private boolean locked(String key, Instant now) {
        Attempts a = attempts.get(key);
        return a != null && a.lockedUntil != null && now.isBefore(a.lockedUntil);
    }

    private void count(String key, int limit, Instant now) {
        Attempts a = attempts.get(key);
        if (a == null || a.windowStart.plus(WINDOW).isBefore(now)) {
            a = new Attempts(now);
            attempts.put(key, a);
        }
        a.failures++;
        if (a.failures >= limit) {
            a.lockedUntil = now.plus(LOCKOUT);
            a.failures = 0;
            a.windowStart = now;
        }
    }

    private static String pairKey(String username, String remoteAddress) {
        return "user:" + username.toLowerCase(Locale.ROOT) + "|" + groupOf(remoteAddress);
    }

    private static String addressKey(String remoteAddress) {
        return "addr:" + groupOf(remoteAddress);
    }

    /**
     * What the counters count by: an IPv6 address's /64 network (written "a:b:c:d::/64"), an IPv4
     * address (also when written as IPv4-mapped IPv6) as it is, and anything else unchanged.
     */
    static String groupOf(String address) {
        if (address == null || address.indexOf(':') < 0 || !IPV6_LITERAL.matcher(address).matches()) {
            return address;
        }
        int zone = address.indexOf('%');
        try {
            InetAddress parsed = InetAddress.getByName(zone < 0 ? address : address.substring(0, zone));
            if (!(parsed instanceof Inet6Address)) {
                return parsed.getHostAddress(); // IPv4-mapped (::ffff:a.b.c.d)
            }
            byte[] b = parsed.getAddress();
            return String.format("%x:%x:%x:%x::/64", ((b[0] & 0xff) << 8) | (b[1] & 0xff), ((b[2] & 0xff) << 8) | (b[3] & 0xff),
                    ((b[4] & 0xff) << 8) | (b[5] & 0xff), ((b[6] & 0xff) << 8) | (b[7] & 0xff));
        } catch (UnknownHostException e) {
            return address;
        }
    }

    private static final class Attempts {
        Instant windowStart;
        int failures;
        Instant lockedUntil;

        Attempts(Instant windowStart) {
            this.windowStart = windowStart;
        }
    }
}
