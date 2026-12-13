package com.mesaro.integration;

import com.mesaro.restaurant.Restaurant;
import com.mesaro.restaurant.RestaurantRepository;
import com.mesaro.security.RestaurantRole;
import com.mesaro.user.UserAccount;
import com.mesaro.user.UserAccountRepository;
import com.mesaro.user.UserRestaurant;
import com.mesaro.user.UserRestaurantRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class StaffAbsenceReasonMigrationTest extends IntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private RestaurantRepository restaurantRepository;
    @Autowired
    private UserAccountRepository userAccountRepository;
    @Autowired
    private UserRestaurantRepository userRestaurantRepository;

    @Test
    void sickIsNoLongerAllowedAndNeutralReasonsAre() {
        String definition = jdbcTemplate.queryForObject(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = 'vacation_reason_valid'",
                String.class
        );
        assertThat(definition).contains("ABSENT");
        assertThat(definition).contains("LEAVE");
        assertThat(definition).doesNotContain("SICK");

        Restaurant restaurant = restaurantRepository.save(new Restaurant("Absence", "absence-" + System.nanoTime(), "UTC"));
        UserAccount staff = userAccountRepository.save(new UserAccount("absence-staff@example.com", "hash"));
        userRestaurantRepository.save(new UserRestaurant(staff, restaurant, RestaurantRole.STAFF));
        LocalDate day = LocalDate.now().plusDays(4);

        jdbcTemplate.update("""
                INSERT INTO vacation (restaurant_id, user_id, type, reason, start_date, end_date, status)
                VALUES (?, ?, 'STAFF_VACATION', 'ABSENT', ?, ?, 'APPROVED')
                """, restaurant.getId(), staff.getId(), day, day);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO vacation (restaurant_id, user_id, type, reason, start_date, end_date, status)
                VALUES (?, ?, 'STAFF_VACATION', 'SICK', ?, ?, 'APPROVED')
                """, restaurant.getId(), staff.getId(), day.plusDays(1), day.plusDays(1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
