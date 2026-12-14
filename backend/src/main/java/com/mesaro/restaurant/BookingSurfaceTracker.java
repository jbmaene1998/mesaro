package com.mesaro.restaurant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records that a guest-facing booking surface was loaded.
 * The write is separate from the read-only availability transaction.
 */
@Service
public class BookingSurfaceTracker {

    private static final Logger log = LoggerFactory.getLogger(BookingSurfaceTracker.class);

    private final JdbcTemplate jdbcTemplate;

    public BookingSurfaceTracker(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSeen(String slug) {
        if (slug == null || slug.isBlank()) {
            return;
        }
        try {
            jdbcTemplate.update(
                    """
                    UPDATE restaurant
                    SET booking_surface_seen_at = (NOW() AT TIME ZONE 'UTC'),
                        updated_at = (NOW() AT TIME ZONE 'UTC'),
                        version = version + 1
                    WHERE slug = ?
                      AND booking_surface_seen_at IS NULL
                    """,
                    slug.trim()
            );
        } catch (RuntimeException ex) {
            log.debug("Could not record booking surface visit");
        }
    }
}
