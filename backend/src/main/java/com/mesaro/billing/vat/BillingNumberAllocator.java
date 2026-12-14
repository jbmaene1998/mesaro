package com.mesaro.billing.vat;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Gapless per-series numbers. Must run inside the transaction that inserts
 * {@link BillingDocument}. {@code SELECT … FOR UPDATE} serialises concurrent
 * issuers; a rollback returns the number to the counter.
 */
@Component
public class BillingNumberAllocator {

    private final JdbcTemplate jdbcTemplate;

    public BillingNumberAllocator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long next(BillingDocumentSeries series) {
        Long current = jdbcTemplate.queryForObject(
                "SELECT next_value FROM billing_number_sequence WHERE series = ? FOR UPDATE",
                Long.class,
                series.name()
        );
        if (current == null) {
            throw new IllegalStateException("Missing billing number series " + series);
        }
        jdbcTemplate.update(
                "UPDATE billing_number_sequence SET next_value = ? WHERE series = ?",
                current + 1,
                series.name()
        );
        return current;
    }

    public static String format(BillingDocumentSeries series, long sequence) {
        String prefix = series == BillingDocumentSeries.CREDIT_NOTE ? "R-" : "F-";
        return prefix + String.format("%06d", sequence);
    }
}
