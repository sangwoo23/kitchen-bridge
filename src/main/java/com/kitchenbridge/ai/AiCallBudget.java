package com.kitchenbridge.ai;

import com.kitchenbridge.common.AppException;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/** Global limit for this database. Count attempts, including timeouts. No input or identity is stored. */
@Component
public class AiCallBudget {
    private final JdbcTemplate db;
    private final int limit;
    private final Clock clock;

    @Autowired
    public AiCallBudget(JdbcTemplate db, @Value("${AI_DAILY_LIMIT:2}") int limit) {
        this(db, limit, Clock.system(ZoneId.of("Asia/Tokyo")));
    }

    AiCallBudget(JdbcTemplate db, int limit, Clock clock) {
        this.db = db;
        this.limit = Math.max(0, limit);
        this.clock = clock;
    }

    @PostConstruct
    void initialize() {
        db.execute("CREATE TABLE IF NOT EXISTS ai_daily_usage (usage_date DATE PRIMARY KEY, attempts INTEGER NOT NULL)");
    }

    public int remaining() {
        int used = db.queryForObject("SELECT COALESCE(MAX(attempts),0) FROM ai_daily_usage WHERE usage_date = ?",
                Integer.class, LocalDate.now(clock));
        return Math.max(0, limit - used);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void reserve() {
        LocalDate today = LocalDate.now(clock);
        db.update("INSERT INTO ai_daily_usage (usage_date, attempts) VALUES (?, 0) ON CONFLICT DO NOTHING", today);
        int changed = db.update("UPDATE ai_daily_usage SET attempts = attempts+1 WHERE usage_date = ? AND attempts < ?",
                today, limit);
        if (changed != 1) throw new AppException(HttpStatus.TOO_MANY_REQUESTS, "error.aiQuota");
    }
}
