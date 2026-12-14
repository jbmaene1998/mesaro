package com.mesaro.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mesaro.audit.AuditEventEntity;
import com.mesaro.audit.AuditEventRepository;
import com.mesaro.audit.AuditEventType;
import com.mesaro.auth.AuthRestaurantSummary;
import com.mesaro.reservation.AdminReservationCreateRequest;
import com.mesaro.security.AuthPrincipal;
import com.mesaro.security.RestaurantRole;
import com.mesaro.security.RestaurantRoleAssignment;
import com.mesaro.restaurant.Restaurant;
import com.mesaro.restaurant.RestaurantRepository;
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
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AdminReservationLifecycleIntegrationTest.MiddayClockConfig.class)
class AdminReservationLifecycleIntegrationTest extends IntegrationTestBase {

    /** Monday 15 June 2026, 12:00 UTC. Seating and the slot stay on this service day. */
    private static final Instant MIDDAY = Instant.parse("2026-06-15T12:00:00Z");
    private static final LocalDate SERVICE_DAY = LocalDate.of(2026, 6, 15);
    private static final LocalTime SLOT = LocalTime.of(12, 20);

    @TestConfiguration
    static class MiddayClockConfig {
        @Bean
        Clock clock() {
            return Clock.fixed(MIDDAY, ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private DiningTableRepository diningTableRepository;

    @Autowired
    private ShiftRepository shiftRepository;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private UserRestaurantRepository userRestaurantRepository;

    @Autowired
    private AuditEventRepository auditEventRepository;

    @Test
    void adminReservationLifecycle_create_seat_complete() throws Exception {
        Restaurant restaurantDraft = new Restaurant("Test", "test", "UTC");
        restaurantDraft.setBookingEnabled(true);
        // 15 minutes still ends before 23:59 when the test runs late in the UTC day.
        restaurantDraft.setDefaultDurationMinutes(15);
        Restaurant restaurant = restaurantRepository.save(restaurantDraft);

        DiningTable table = new DiningTable(restaurant, "T1", 4);
        diningTableRepository.save(table);

        Shift shift = new Shift(restaurant, "Service", SERVICE_DAY.getDayOfWeek(),
                LocalTime.of(0, 0), LocalTime.of(23, 59), 50);
        shift.setStatus(ShiftStatus.ACTIVE);
        shiftRepository.save(shift);

        IntegrationOwners.attachOwner(userAccountRepository, userRestaurantRepository, restaurant);
        UserAccount staff = userAccountRepository.save(new UserAccount("staff@example.com", "hash"));
        userRestaurantRepository.save(new UserRestaurant(staff, restaurant, RestaurantRole.MANAGER));

        Authentication auth = authFor(staff.getId(), staff.getEmail(), restaurant.getId(), RestaurantRole.MANAGER);

        AdminReservationCreateRequest createRequest = new AdminReservationCreateRequest(
                SERVICE_DAY,
                SLOT,
                2,
                "Walk-in Guest",
                "guest@example.com",
                "555-0100",
                "Notes",
                null,
                null,
                null,
                null
        );

        MvcResult createResult = mockMvc.perform(post("/api/admin/reservations")
                        .with(authentication(auth))
                        .param("restaurantId", restaurant.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"))
                .andReturn();

        JsonNode createJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long reservationId = createJson.path("data").path("id").asLong();
        String createVersion = "\"" + createJson.path("data").path("version").asLong() + "\"";

        MvcResult seatResult = mockMvc.perform(post("/api/admin/reservations/{id}/seat", reservationId)
                        .with(authentication(auth))
                        .param("restaurantId", restaurant.getId().toString())
                        .header("If-Match", createVersion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SEATED"))
                .andReturn();
        String seatedVersion = "\"" + objectMapper.readTree(seatResult.getResponse().getContentAsString())
                .path("data").path("version").asLong() + "\"";

        mockMvc.perform(post("/api/admin/reservations/{id}/complete", reservationId)
                        .with(authentication(auth))
                        .param("restaurantId", restaurant.getId().toString())
                        .header("If-Match", seatedVersion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        List<AuditEventEntity> events = auditEventRepository.findByRestaurantIdAndEventTypeInOrderByIdAsc(
                restaurant.getId(),
                List.of(
                        AuditEventType.RESERVATION_CREATED,
                        AuditEventType.RESERVATION_SEATED,
                        AuditEventType.RESERVATION_COMPLETED
                )
        );

        assertThat(events).hasSize(3);
        assertThat(events)
                .extracting(AuditEventEntity::getEventType)
                .containsExactly(
                        AuditEventType.RESERVATION_CREATED,
                        AuditEventType.RESERVATION_SEATED,
                        AuditEventType.RESERVATION_COMPLETED
                );
        assertThat(events)
                .extracting(AuditEventEntity::getActorUserId)
                .containsOnly(staff.getId());
    }

    @Test
    void walkIn_createWithSeatImmediately_setsSeatedStatus() throws Exception {
        Restaurant restaurantDraft = new Restaurant("Test Seat", "test-seat", "UTC");
        restaurantDraft.setBookingEnabled(true);
        // 15 minutes still ends before 23:59 when the test runs late in the UTC day.
        restaurantDraft.setDefaultDurationMinutes(15);
        Restaurant restaurant = restaurantRepository.save(restaurantDraft);

        DiningTable table = new DiningTable(restaurant, "T1", 4);
        diningTableRepository.save(table);

        Shift shift = new Shift(restaurant, "Service", SERVICE_DAY.getDayOfWeek(),
                LocalTime.of(0, 0), LocalTime.of(23, 59), 50);
        shift.setStatus(ShiftStatus.ACTIVE);
        shiftRepository.save(shift);

        IntegrationOwners.attachOwner(userAccountRepository, userRestaurantRepository, restaurant);
        UserAccount staff = userAccountRepository.save(new UserAccount("staff-seat@example.com", "hash"));
        userRestaurantRepository.save(new UserRestaurant(staff, restaurant, RestaurantRole.MANAGER));

        Authentication auth = authFor(staff.getId(), staff.getEmail(), restaurant.getId(), RestaurantRole.MANAGER);

        AdminReservationCreateRequest createRequest = new AdminReservationCreateRequest(
                SERVICE_DAY,
                SLOT,
                2,
                "Walk-in Guest",
                null,
                "555-0100",
                "Notes",
                null,
                List.of(table.getId()),
                null,
                true
        );

        mockMvc.perform(post("/api/admin/reservations")
                        .with(authentication(auth))
                        .param("restaurantId", restaurant.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("SEATED"))
                .andExpect(jsonPath("$.data.guestEmail").value(""));
    }

    private Authentication authFor(Long userId, String email, Long restaurantId, RestaurantRole role) {
        AuthRestaurantSummary summary = new AuthRestaurantSummary(restaurantId, role);
        RestaurantRoleAssignment assignment = new RestaurantRoleAssignment(restaurantId, role);
        AuthPrincipal principal = new AuthPrincipal(userId, email, List.of(summary), List.of(assignment));
        return new UsernamePasswordAuthenticationToken(principal, null, List.of());
    }
}
