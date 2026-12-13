package com.mesaro.onboarding;

/**
 * Real account facts for the owner setup guide.
 * No guest names, emails, or reservation details.
 */
public record OnboardingGuideResponse(
        boolean vatVerified,
        boolean emailVerified,
        boolean shiftsConfigured,
        boolean tablesConfigured,
        boolean bookingSurfaceSeen,
        boolean testBookingRecorded,
        String restaurantSlug,
        boolean bookingEnabled
) {
}
