package com.helmifr.library.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * When a record stays locked by someone else's change for longer than the database waits (a lock
 * timeout or deadlock), the reader is asked to try again in their language, instead of getting an
 * unexplained server error.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("A record locked by another change: try again")
class LockFailureAnswerTest {

    static final String ENGLISH = "Someone else is changing the same record. Please try again in a moment.";
    static final String INDONESIAN = "Data yang sama sedang diubah orang lain. Silakan coba lagi sebentar lagi.";

    @Autowired ApiExceptionHandler handler;
    MockMvc mvc;

    @RestController
    static class Locked {
        @GetMapping("/locked/{kind}")
        String fail(@PathVariable String kind) {
            Supplier<RuntimeException> failure = switch (kind) {
                case "lock-timeout" -> () -> new CannotAcquireLockException("Lock wait timeout exceeded");
                case "pessimistic" -> () -> new PessimisticLockingFailureException("Deadlock found");
                case "jpa-lock" -> () -> new jakarta.persistence.PessimisticLockException("could not obtain lock");
                case "jpa-timeout" -> () -> new jakarta.persistence.LockTimeoutException("lock timeout");
                default -> throw new IllegalArgumentException(kind);
            };
            throw failure.get();
        }
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new Locked()).setControllerAdvice(handler).build();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"lock-timeout", "pessimistic", "jpa-lock", "jpa-timeout"})
    @DisplayName("a lock timeout or deadlock answers 503 with Retry-After and a message to try again (English)")
    void english(String kind) throws Exception {
        mvc.perform(get("/locked/" + kind).header("Accept-Language", "en"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "2"))
                .andExpect(jsonPath("$.detail").value(ENGLISH));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"lock-timeout", "jpa-lock"})
    @DisplayName("the same answer in Bahasa Indonesia")
    void indonesian(String kind) throws Exception {
        mvc.perform(get("/locked/" + kind).header("Accept-Language", "id"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value(INDONESIAN));
    }
}
