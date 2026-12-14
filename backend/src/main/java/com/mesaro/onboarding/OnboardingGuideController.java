package com.mesaro.onboarding;

import com.mesaro.common.ApiResponse;
import com.mesaro.security.AuthPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/restaurants/{id}/onboarding-guide")
@Tag(name = "Onboarding", description = "Owner setup guide derived from account state")
public class OnboardingGuideController {

    private final OnboardingGuideService onboardingGuideService;

    public OnboardingGuideController(OnboardingGuideService onboardingGuideService) {
        this.onboardingGuideService = onboardingGuideService;
    }

    @GetMapping
    @PreAuthorize("@restaurantAccessGuard.hasAtLeastRole(#id, 'OWNER')")
    @Operation(summary = "Setup guide status", description = "Completion flags from stored account state. No guest data.")
    public ApiResponse<OnboardingGuideResponse> status(@PathVariable Long id) {
        AuthPrincipal principal = currentPrincipal();
        return ApiResponse.success(onboardingGuideService.status(principal.getUserId(), id));
    }

    private AuthPrincipal currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new AuthenticationCredentialsNotFoundException("Authentication required");
        }
        return principal;
    }
}
