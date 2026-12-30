package com.kitchenbridge.ai;

import com.kitchenbridge.common.AppException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.*;

class AiCallBudgetTest {
    private final JdbcTemplate db = new JdbcTemplate(new DriverManagerDataSource(
            "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", ""));
    private final Clock now = Clock.fixed(Instant.parse("2026-12-29T14:59:59Z"), ZoneId.of("Asia/Tokyo"));

    @Test void persistsAcrossRestartsAndResetsAtMidnightInJapan() {
        var first = new AiCallBudget(db, 2, now);
        first.initialize();
        first.reserve();
        var second = new AiCallBudget(db, 2, now);
        second.initialize();
        assertThat(second.remaining()).isEqualTo(1);
        second.reserve();
        assertThatThrownBy(first::reserve).isInstanceOf(AppException.class).hasMessage("error.aiQuota");
        assertThat(second.remaining()).isZero();
        var tomorrow = new AiCallBudget(db, 2, Clock.offset(now, java.time.Duration.ofSeconds(1)));
        assertThat(tomorrow.remaining()).isEqualTo(2);
        var disabled = new AiCallBudget(db, 0, now);
        assertThatThrownBy(disabled::reserve).hasMessage("error.aiQuota");
    }

    @Test void concurrentRequestsCannotOverspend() throws Exception {
        var budget = new AiCallBudget(db, 2, now);
        budget.initialize();
        try (var pool = Executors.newFixedThreadPool(8)) {
            Callable<Integer> request = () -> {
                try { budget.reserve(); return 1; }
                catch (AppException e) {
                    assertThat(e.getMessage()).isEqualTo("error.aiQuota");
                    return 0;
                }
            };
            var results = pool.invokeAll(IntStream.range(0, 12).mapToObj(i -> request).toList());
            int successes = 0;
            for (var result : results) successes += result.get();
            assertThat(successes).isEqualTo(2);
        }
    }
}
