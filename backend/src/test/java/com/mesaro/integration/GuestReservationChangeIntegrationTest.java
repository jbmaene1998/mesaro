package com.mesaro.integration;

import com.mesaro.infra.TokenService;
import com.mesaro.reservation.Reservation;
import com.mesaro.reservation.ReservationRepository;
import com.mesaro.restaurant.Restaurant;
import com.mesaro.restaurant.RestaurantRepository;
import com.mesaro.security.RestaurantRole;
import com.mesaro.shift.Shift;
import com.mesaro.shift.ShiftRepository;
import com.mesaro.shift.ShiftStatus;
import com.mesaro.table.DiningTable;
import com.mesaro.table.DiningTableRepository;
import com.mesaro.user.UserAccount;
import com.mesaro.user.UserAccountRepository;
import com.mesaro.user.UserRestaurant;
import com.mesaro.user.UserRestaurantRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GuestReservationChangeIntegrationTest extends IntegrationTestBase {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private RestaurantRepository restaurantRepository;
    @Autowired
    private DiningTableRepository diningTableRepository;
    @Autowired
    private ShiftRepository shiftRepository;
    @Autowired
    private ReservationRepository reservationRepository;
    @Autowired
    private UserAccountRepository userAccountRepository;
    @Autowired
    private UserRestaurantRepository userRestaurantRepository;
    @Autowired
    private TokenService tokenService;

    @Test
    void guestCanChangeDateTimeAndPartySizeWhenTheSlotIsFree() throws Exception {
        LocalDate date = LocalDate.now(ZoneId.of("UTC")).plusDays(2);
        Fixture fixture = openRestaurant(date, 4, 20);
        String token = "change-token-ok";
        Reservation reservation = reservation(fixture, "RES-CHG-OK", token, date, LocalTime.of(19, 0), 2);

        mockMvc.perform(post("/api/reservations/{code}/change", reservation.getConfirmationCode())
                        .header("X-Cancel-Token", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"date":"%s","time":"20:00","partySize":3}
                                """.formatted(date)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.partySize").value(3))
                .andExpect(jsonPath("$.data.time").value("20:00:00"))
                .andExpect(jsonPath("$.data.date").value(date.toString()))
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
    }

    @Test
    void changeUsesTheSameCapacityRuleAsANewBooking() throws Exception {
        LocalDate date = LocalDate.now(ZoneId.of("UTC")).plusDays(2);
        Fixture fixture = openRestaurant(date, 6, 2);
        String token = "change-token-capacity";
        Reservation reservation = reservation(fixture, "RES-CHG-CAP", token, date, LocalTime.of(19, 0), 2);

        mockMvc.perform(post("/api/reservations/{code}/change", reservation.getConfirmationCode())
                        .header("X-Cancel-Token", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"date":"%s","time":"19:00","partySize":3}
                                """.formatted(date)))
                .andExpect(status().isConflict());
    }

    @Test
    void changeRejectsASlotHeldByAnotherReservation() throws Exception {
        LocalDate date = LocalDate.now(ZoneId.of("UTC")).plusDays(2);
        Fixture fixture = openRestaurant(date, 4, 20);
        String token = "change-token-busy";
        Reservation reservation = reservation(fixture, "RES-CHG-A", token, date, LocalTime.of(18, 0), 2);
        reservation(fixture, "RES-CHG-B", "other-token", date, LocalTime.of(20, 30), 2);

        mockMvc.perform(post("/api/reservations/{code}/change", reservation.getConfirmationCode())
                        .header("X-Cancel-Token", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"date":"%s","time":"20:30","partySize":2}
                                """.formatted(date)))
                .andExpect(status().isConflict());
    }

    @Test
    void wrongTokenCannotChangeTheReservation() throws Exception {
        LocalDate date = LocalDate.now(ZoneId.of("UTC")).plusDays(2);
        Fixture fixture = openRestaurant(date, 4, 20);
        Reservation reservation = reservation(fixture, "RES-CHG-TOK", "real-token", date, LocalTime.of(19, 0), 2);

        mockMvc.perform(post("/api/reservations/{code}/change", reservation.getConfirmationCode())
                        .header("X-Cancel-Token", "wrong-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"date":"%s","time":"20:00","partySize":2}
                                """.formatted(date)))
                .andExpect(status().isNotFound());
    }

    @Test
    void cannotChangeAfterTheReservationHasStarted() throws Exception {
        LocalDate yesterday = LocalDate.now(ZoneId.of("UTC")).minusDays(1);
        Fixture fixture = openRestaurant(yesterday, 4, 20);
        String token = "change-token-past";
        Reservation reservation = reservation(fixture, "RES-CHG-PAST", token, yesterday, LocalTime.of(19, 0), 2);
        LocalDate future = LocalDate.now(ZoneId.of("UTC")).plusDays(2);

        mockMvc.perform(post("/api/reservations/{code}/change", reservation.getConfirmationCode())
                        .header("X-Cancel-Token", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"date":"%s","time":"20:00","partySize":2}
                                """.formatted(future)))
                .andExpect(status().isConflict());
    }

    private Fixture openRestaurant(LocalDate serviceDate, int seats, int maxCovers) {
        String suffix = Long.toString(System.nanoTime());
        Restaurant restaurant = restaurantRepository.save(new Restaurant("Change Bistro", "change-" + suffix, "UTC"));
        restaurant.setBookingEnabled(true);
        restaurant = restaurantRepository.save(restaurant);

        UserAccount owner = userAccountRepository.save(new UserAccount("owner-" + suffix + "@example.com", "hash"));
        userRestaurantRepository.save(new UserRestaurant(owner, restaurant, RestaurantRole.OWNER));

        DiningTable table = diningTableRepository.save(new DiningTable(restaurant, "T1", seats));
        Shift shift = new Shift(restaurant, "Dinner", serviceDate.getDayOfWeek(), LocalTime.of(18, 0), LocalTime.of(22, 0), maxCovers);
        shift.setStatus(ShiftStatus.ACTIVE);
        shift = shiftRepository.save(shift);
        return new Fixture(restaurant, table, shift);
    }

    private Reservation reservation(Fixture fixture, String code, String rawToken, LocalDate date, LocalTime time, int partySize) {
        Instant start = date.atTime(time).atZone(ZoneId.of("UTC")).toInstant();
        Reservation reservation = new Reservation(
                fixture.restaurant(),
                fixture.shift(),
                code,
                "Guest Example",
                "guest-" + code.toLowerCase() + "@example.com",
                partySize,
                start,
                start.plus(90, ChronoUnit.MINUTES)
        );
        reservation.setCancelTokenHash(tokenService.hashToken(rawToken));
        reservation.setCancelTokenExpiresAtUtc(Instant.now().plus(7, ChronoUnit.DAYS));
        reservation.addTable(fixture.table());
        return reservationRepository.save(reservation);
    }

    private record Fixture(Restaurant restaurant, DiningTable table, Shift shift) {
    }
}
