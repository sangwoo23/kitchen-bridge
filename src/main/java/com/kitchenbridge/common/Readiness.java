package com.kitchenbridge.common;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
public class Readiness {
    private final JdbcTemplate db;
    public Readiness(JdbcTemplate db) { this.db=db; }
    @GetMapping("/api/health")
    public ResponseEntity<Map<String,String>> health() {
        try {
            db.queryForList("select id from user_accounts where 1=0");
            return ResponseEntity.ok(Map.of("status","ok"));
        } catch (org.springframework.dao.DataAccessException unavailable) {
            return ResponseEntity.status(503).body(Map.of("status","unavailable"));
        }
    }
}
