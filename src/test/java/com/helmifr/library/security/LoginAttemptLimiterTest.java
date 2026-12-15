package com.helmifr.library.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Login attempt limiter")
class LoginAttemptLimiterTest {

    @Test
    @DisplayName("5 failures for one username from one address block that pair only")
    void perUsernameAndAddress() {
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(Clock.systemUTC());
        for (int i = 0; i < LoginAttemptLimiter.MAX_FAILURES; i++) {
            limiter.recordFailure("siti", "203.0.113.5");
        }
        assertThat(limiter.isBlocked("siti", "203.0.113.5")).isTrue();
        assertThat(limiter.isBlocked("siti", "198.51.100.7")).as("another visitor").isFalse();
    }

    @Test
    @DisplayName("one address trying many usernames (password spraying) is blocked as a whole")
    void perAddress() {
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(Clock.systemUTC());
        for (int i = 0; i < LoginAttemptLimiter.MAX_FAILURES_PER_ADDRESS; i++) {
            limiter.recordFailure("user" + i, "203.0.113.5");
        }
        assertThat(limiter.isBlocked("someone-new", "203.0.113.5")).isTrue();
        assertThat(limiter.isBlocked("someone-new", "198.51.100.7")).isFalse();
    }

    @Test
    @DisplayName("memory stays bounded when an attacker sprays unique usernames")
    void boundedMemory() {
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(Clock.systemUTC(), 100);
        for (int i = 0; i < 10_000; i++) {
            limiter.recordFailure("user" + i, "10.0.0." + (i % 250));
        }
        assertThat(limiter.trackedEntries()).isLessThanOrEqualTo(100);
    }

    @Test
    @DisplayName("IPv6: a visitor's whole /64 counts as one address, so rotating addresses within it does not escape the limits")
    void ipv6PerSlash64() {
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(Clock.systemUTC());
        for (int i = 0; i < LoginAttemptLimiter.MAX_FAILURES_PER_ADDRESS; i++) {
            limiter.recordFailure("user" + i, "2001:db8:1:2::" + Integer.toHexString(i + 1));
        }
        assertThat(limiter.isBlocked("someone-new", "2001:db8:1:2:ffff:ffff:ffff:ffff")).isTrue();
        assertThat(limiter.isBlocked("someone-new", "2001:db8:1:3::1")).as("the next /64").isFalse();

        for (int i = 0; i < LoginAttemptLimiter.MAX_FAILURES; i++) {
            limiter.recordFailure("siti", "2001:0DB8:0009:0000:0000:0000:0000:000" + (i + 1));
        }
        assertThat(limiter.isBlocked("siti", "2001:db8:9::abcd")).as("same /64, any spelling").isTrue();
        assertThat(limiter.isBlocked("siti", "2001:db8:a::1")).isFalse();
    }

    @Test
    @DisplayName("IPv4, IPv4-mapped IPv6 and unparseable addresses are each still counted on their own")
    void ipv4AndOddAddresses() {
        assertThat(LoginAttemptLimiter.groupOf("203.0.113.5")).isEqualTo("203.0.113.5");
        assertThat(LoginAttemptLimiter.groupOf("::ffff:203.0.113.5")).isEqualTo("203.0.113.5");
        assertThat(LoginAttemptLimiter.groupOf("fe80::1%eth0")).isEqualTo("fe80:0:0:0::/64");
        assertThat(LoginAttemptLimiter.groupOf("not-an-address.example")).isEqualTo("not-an-address.example");
        assertThat(LoginAttemptLimiter.groupOf("unknown")).isEqualTo("unknown");
        assertThat(LoginAttemptLimiter.groupOf(".1:2")).as("not an address literal: never looked up").isEqualTo(".1:2");
    }
}
