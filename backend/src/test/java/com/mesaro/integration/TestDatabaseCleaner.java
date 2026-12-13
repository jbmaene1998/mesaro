package com.mesaro.integration;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.stream.Collectors;

public class TestDatabaseCleaner {

    private final JdbcTemplate jdbcTemplate;

    public TestDatabaseCleaner(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void clean() {
        List<String> tableNames = jdbcTemplate.queryForList(
                "SELECT tablename FROM pg_tables " +
                        "WHERE schemaname = 'public' " +
                        "AND tablename <> 'flyway_schema_history'",
                String.class);

        if (tableNames.isEmpty()) {
            return;
        }

        String tables = tableNames.stream()
                .map(name -> "\"" + name + "\"")
                .collect(Collectors.joining(", "));
        String sql = "TRUNCATE " + tables + " RESTART IDENTITY CASCADE";

        // The hold-expiry scheduler can hold a row lock while the next test truncates.
        for (int attempt = 1; attempt <= 5; attempt++) {
            try {
                jdbcTemplate.execute(sql);
                return;
            } catch (DataAccessException ex) {
                if (attempt == 5 || !isDeadlock(ex)) {
                    throw ex;
                }
                try {
                    Thread.sleep(50L * attempt);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw ex;
                }
            }
        }
    }

    private static boolean isDeadlock(Throwable error) {
        Throwable cursor = error;
        while (cursor != null) {
            String message = cursor.getMessage();
            if (message != null && message.toLowerCase().contains("deadlock")) {
                return true;
            }
            cursor = cursor.getCause();
        }
        return false;
    }
}
