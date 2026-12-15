package com.helmifr.library.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The hourly limits hold when many requests from one address arrive at the same moment. */
@DisplayName("Rate limits under simultaneous requests")
class RateLimitRaceTest {

    private static final int THREADS = 16;
    private static final int ROUNDS = 300;
    private static final ExecutorService POOL = Executors.newFixedThreadPool(THREADS);

    @AfterAll
    static void stop() {
        POOL.shutdownNow();
    }

    /** Runs {@code attempt} on every thread at once, on a fresh limiter each round; the most that got through. */
    private static <T> int mostAllowed(Supplier<T> limiter, java.util.function.Function<T, BooleanSupplier> attempt)
            throws Exception {
        int most = 0;
        for (int round = 0; round < ROUNDS; round++) {
            BooleanSupplier call = attempt.apply(limiter.get());
            CyclicBarrier start = new CyclicBarrier(THREADS);
            AtomicInteger allowed = new AtomicInteger();
            List<Future<?>> done = new ArrayList<>();
            for (int t = 0; t < THREADS; t++) {
                done.add(POOL.submit(() -> {
                    start.await();
                    if (call.getAsBoolean()) {
                        allowed.incrementAndGet();
                    }
                    return null;
                }));
            }
            for (Future<?> f : done) {
                f.get();
            }
            most = Math.max(most, allowed.get());
        }
        return most;
    }

    @Test
    @DisplayName("password reset: never more than 5 requests an hour from one address, even all at once")
    void passwordResetPerAddress() throws Exception {
        int most = mostAllowed(() -> new PasswordResetLimiter(Clock.systemUTC()), l -> () -> l.allowRequest("10.0.0.1"));
        assertThat(most).isEqualTo(PasswordResetLimiter.PER_ADDRESS);
    }

    @Test
    @DisplayName("password reset: never more than 3 links an hour to one account, even all at once")
    void passwordResetPerAccount() throws Exception {
        int most = mostAllowed(() -> new PasswordResetLimiter(Clock.systemUTC()), l -> () -> l.allowLink(42L));
        assertThat(most).isEqualTo(PasswordResetLimiter.PER_ACCOUNT);
    }

    @Test
    @DisplayName("sign-ups: at most the hourly number from one address, even all at once; a refused one is given back")
    void signUpReservations() throws Exception {
        int most = mostAllowed(() -> new SignUpLimiter(Clock.systemUTC(), 3), l -> () -> l.tryReserve("10.0.0.2"));
        assertThat(most).isEqualTo(3);

        SignUpLimiter limiter = new SignUpLimiter(Clock.systemUTC(), 1);
        assertThat(limiter.tryReserve("10.0.0.3")).isTrue();
        limiter.release("10.0.0.3");
        assertThat(limiter.tryReserve("10.0.0.3")).isTrue();
        assertThat(limiter.tryReserve("10.0.0.3")).isFalse();
    }
}
