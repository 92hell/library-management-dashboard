package com.helmifr.library.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Sign-ups from one address sent at the same moment, the way a script would: the hourly cap holds.
 * No test transaction (each request commits, as in production), on a database of its own.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=${test.isolated-db.prefix}signups${test.isolated-db.suffix}",
        "library.security.max-signups-per-hour=3"})
@DisplayName("Sign-up limit under simultaneous requests (no test transaction)")
class SignUpRaceTest {

    private static final int AT_ONCE = 8;
    private static final ExecutorService POOL = Executors.newFixedThreadPool(AT_ONCE);

    @Autowired MockMvc mvc;

    @AfterAll
    static void stop() {
        POOL.shutdownNow();
    }

    private int register(String address, int n) throws Exception {
        String user = "race" + n + "x" + System.nanoTime() % 1_000_000;
        return mvc.perform(MockMvcRequestBuilders.post("/api/auth/register")
                        .with(SecurityMockMvcRequestPostProcessors.csrf())
                        .with(r -> { r.setRemoteAddr(address); return r; })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "%s", "password": "a-long-password", "name": "Race Runner %d",
                                 "email": "%s@example.org", "phone": "0812%07d", "dateOfBirth": "1995-03-04"}"""
                                .formatted(user, n, user, n)))
                .andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("8 sign-ups from one address at the same moment: 3 accounts are created, the rest are refused")
    void simultaneousSignUps() throws Exception {
        String address = "203.0.113.77";
        CyclicBarrier start = new CyclicBarrier(AT_ONCE);
        List<Future<Integer>> answers = new ArrayList<>();
        for (int i = 0; i < AT_ONCE; i++) {
            int n = i;
            answers.add(POOL.submit(() -> {
                start.await();
                return register(address, n);
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> answer : answers) {
            statuses.add(answer.get());
        }

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(3);
        assertThat(statuses).filteredOn(s -> s == 429).hasSize(AT_ONCE - 3);
    }
}
