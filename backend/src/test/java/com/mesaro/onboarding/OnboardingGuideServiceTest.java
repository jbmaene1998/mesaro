package com.mesaro.onboarding;

import com.mesaro.billing.vat.VatValidationStatus;
import com.mesaro.reservation.ReservationRepository;
import com.mesaro.restaurant.Restaurant;
import com.mesaro.restaurant.RestaurantService;
import com.mesaro.shift.ShiftRepository;
import com.mesaro.shift.ShiftStatus;
import com.mesaro.table.DiningTableRepository;
import com.mesaro.user.UserAccount;
import com.mesaro.user.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OnboardingGuideServiceTest {

    @Mock private UserAccountRepository userAccountRepository;
    @Mock private RestaurantService restaurantService;
    @Mock private ShiftRepository shiftRepository;
    @Mock private DiningTableRepository diningTableRepository;
    @Mock private ReservationRepository reservationRepository;

    private OnboardingGuideService service;

    @BeforeEach
    void setUp() {
        service = new OnboardingGuideService(
                userAccountRepository,
                restaurantService,
                shiftRepository,
                diningTableRepository,
                reservationRepository
        );
    }

    @Test
    void readsStoredFactsInsteadOfClickState() {
        UserAccount owner = new UserAccount("owner@example.com", "hash");
        owner.markEmailUnverified();
        owner.setVatValidationStatus(VatValidationStatus.VALID);
        Restaurant restaurant = new Restaurant("North", "north", "Europe/Brussels");
        restaurant.setBookingEnabled(true);
        restaurant.setBookingSurfaceSeenAt(Instant.parse("2026-02-01T00:00:00Z"));

        when(userAccountRepository.findById(5L)).thenReturn(Optional.of(owner));
        when(restaurantService.findByIdWithAccess(9L)).thenReturn(restaurant);
        when(shiftRepository.existsByRestaurantIdAndStatus(9L, ShiftStatus.ACTIVE)).thenReturn(true);
        when(diningTableRepository.existsByRestaurantId(9L)).thenReturn(false);
        when(reservationRepository.existsByRestaurant_Id(9L)).thenReturn(false);

        OnboardingGuideResponse status = service.status(5L, 9L);

        assertThat(status.vatVerified()).isTrue();
        assertThat(status.emailVerified()).isFalse();
        assertThat(status.shiftsConfigured()).isTrue();
        assertThat(status.tablesConfigured()).isFalse();
        assertThat(status.bookingSurfaceSeen()).isTrue();
        assertThat(status.testBookingRecorded()).isFalse();
        assertThat(status.restaurantSlug()).isEqualTo("north");
        assertThat(status.bookingEnabled()).isTrue();
    }
}
