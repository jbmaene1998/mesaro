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
                .sorted()
                .map(name -> "\"" + name + "\"")
                .collect(Collectors.joining(", "));

        // Two connections can deadlock if one still holds a row lock from the
        // previous test while this TRUNCATE takes AccessExclusiveLock.
        DataAccessException last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                jdbcTemplate.execute("TRUNCATE " + tables + " RESTART IDENTITY CASCADE");
                return;
            } catch (DataAccessException ex) {
                last = ex;
                if (ex.getMessage() == null || !ex.getMessage().toLowerCase().contains("deadlock")) {
                    throw ex;
                }
            }
        }
        throw last;
    }
}
