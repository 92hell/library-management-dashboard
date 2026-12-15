package com.helmifr.library.security;

import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Caps successful self-registrations per network address (default 3 an hour), so the sign-up form
 * cannot be used to mass-create accounts. In memory and bounded, like LoginAttemptLimiter.
 */
@Component
public class SignUpLimiter {

    private final HourlyCounter signUps;

    public SignUpLimiter(Clock clock, @Value("${library.security.max-signups-per-hour:3}") int maxPerHour) {
        this.signUps = new HourlyCounter(clock, maxPerHour);
    }

    /**
     * Reserves one of the address's sign-ups for this hour before the account is created; false when
     * none is left. Checking and counting in one step keeps simultaneous sign-ups from all passing the
     * check. Give the reservation back with {@link #release} when the sign-up is refused.
     */
    public boolean tryReserve(String address) {
        return signUps.tryAcquire(address);
    }

    /** Gives back a reservation whose sign-up did not create an account. */
    public void release(String address) {
        signUps.release(address);
    }
}
