package com.mesaro.integration;

import com.mesaro.auth.AuthRestaurantSummary;
import com.mesaro.reservation.Reservation;
import com.mesaro.reservation.ReservationRepository;
import com.mesaro.restaurant.Restaurant;
import com.mesaro.restaurant.RestaurantRepository;
import com.mesaro.security.AuthPrincipal;
import com.mesaro.security.RestaurantRole;
import com.mesaro.security.RestaurantRoleAssignment;
import com.mesaro.user.UserAccount;
import com.mesaro.user.UserAccountRepository;
import com.mesaro.user.UserRestaurant;
import com.mesaro.user.UserRestaurantRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RestaurantDataExportAuthorizationTest extends IntegrationTestBase {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private RestaurantRepository restaurantRepository;
    @Autowired
    private ReservationRepository reservationRepository;
    @Autowired
    private UserAccountRepository userAccountRepository;
    @Autowired
    private UserRestaurantRepository userRestaurantRepository;

    @Test
    void ownerExportsOnlyTheirRestaurantAndOthersAreRejected() throws Exception {
        Restaurant own = restaurantRepository.save(new Restaurant("Own", "own-" + System.nanoTime(), "UTC"));
        Restaurant other = restaurantRepository.save(new Restaurant("Other", "other-" + System.nanoTime(), "UTC"));
        UserAccount owner = userAccountRepository.save(new UserAccount("export-owner@example.com", "hash"));
        UserAccount staff = userAccountRepository.save(new UserAccount("export-staff@example.com", "hash"));
        userRestaurantRepository.save(new UserRestaurant(owner, own, RestaurantRole.OWNER));
        userRestaurantRepository.save(new UserRestaurant(staff, own, RestaurantRole.STAFF));

        saveGuest(own, "RES-OWN-1", "own-guest@example.com");
        saveGuest(own, "RES-OWN-2", "own-guest@example.com");
        saveGuest(other, "RES-OTHER-1", "other-guest@example.com");

        Authentication ownerAuth = authFor(owner, own.getId(), RestaurantRole.OWNER);
        Authentication staffAuth = authFor(staff, own.getId(), RestaurantRole.STAFF);

        mockMvc.perform(get("/api/restaurants/{id}/exports/reservations", own.getId())
                        .with(SecurityMockMvcRequestPostProcessors.authentication(ownerAuth)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("own-guest@example.com")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("other-guest@example.com"))));

        mockMvc.perform(get("/api/restaurants/{id}/exports/guests", own.getId())
                        .with(SecurityMockMvcRequestPostProcessors.authentication(ownerAuth)))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("own-guest@example.com")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(",2")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("other-guest@example.com"))));

        mockMvc.perform(get("/api/restaurants/{id}/exports/reservations", other.getId())
                        .with(SecurityMockMvcRequestPostProcessors.authentication(ownerAuth)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/restaurants/{id}/exports/guests", own.getId())
                        .with(SecurityMockMvcRequestPostProcessors.authentication(staffAuth)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/restaurants/{id}/exports/reservations", own.getId()))
                .andExpect(status().isUnauthorized());
    }

    private void saveGuest(Restaurant restaurant, String code, String email) {
        var start = LocalDate.now(ZoneId.of("UTC")).plusDays(3).atTime(19, 0).atZone(ZoneId.of("UTC")).toInstant();
        Reservation reservation = new Reservation(
                restaurant,
                null,
                code,
                "Synthetic Guest",
                email,
                2,
                start,
                start.plusSeconds(5400)
        );
        reservationRepository.save(reservation);
    }

    private Authentication authFor(UserAccount user, Long restaurantId, RestaurantRole role) {
        AuthRestaurantSummary summary = new AuthRestaurantSummary(restaurantId, role);
        RestaurantRoleAssignment assignment = new RestaurantRoleAssignment(restaurantId, role);
        AuthPrincipal principal = new AuthPrincipal(user.getId(), user.getEmail(), List.of(summary), List.of(assignment));
        return new UsernamePasswordAuthenticationToken(principal, null, List.of());
    }
}
