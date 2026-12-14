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
import com.mesaro.common.exception.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OnboardingGuideService {

    private final UserAccountRepository userAccountRepository;
    private final RestaurantService restaurantService;
    private final ShiftRepository shiftRepository;
    private final DiningTableRepository diningTableRepository;
    private final ReservationRepository reservationRepository;

    public OnboardingGuideService(UserAccountRepository userAccountRepository,
                                  RestaurantService restaurantService,
                                  ShiftRepository shiftRepository,
                                  DiningTableRepository diningTableRepository,
                                  ReservationRepository reservationRepository) {
        this.userAccountRepository = userAccountRepository;
        this.restaurantService = restaurantService;
        this.shiftRepository = shiftRepository;
        this.diningTableRepository = diningTableRepository;
        this.reservationRepository = reservationRepository;
    }

    @Transactional(readOnly = true)
    public OnboardingGuideResponse status(Long userId, Long restaurantId) {
        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found"));
        Restaurant restaurant = restaurantService.findByIdWithAccess(restaurantId);
        boolean shiftsConfigured = shiftRepository.existsByRestaurantIdAndStatus(
                restaurantId, ShiftStatus.ACTIVE);
        boolean tablesConfigured = diningTableRepository.existsByRestaurantId(restaurantId);
        boolean testBookingRecorded = reservationRepository.existsByRestaurant_Id(restaurantId);
        return new OnboardingGuideResponse(
                user.getVatValidationStatus() == VatValidationStatus.VALID,
                user.isEmailVerified(),
                shiftsConfigured,
                tablesConfigured,
                restaurant.getBookingSurfaceSeenAt() != null,
                testBookingRecorded,
                restaurant.getSlug(),
                restaurant.isBookingEnabled()
        );
    }
}
