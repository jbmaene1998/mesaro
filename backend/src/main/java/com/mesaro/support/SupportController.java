package com.mesaro.support;

import com.mesaro.common.ApiResponse;
import com.mesaro.security.AuthPrincipal;
import com.mesaro.security.RestaurantContextHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/support")
@Tag(name = "Support", description = "In-app support requests")
@Validated
public class SupportController {

    private final SupportContactService supportContactService;

    public SupportController(SupportContactService supportContactService) {
        this.supportContactService = supportContactService;
    }

    @PostMapping
    @Operation(summary = "Contact support", description = "Queue a support email. Restaurant id and app version are added on the server. Guest data is not attached.")
    public ApiResponse<Void> submit(@Valid @RequestBody SupportRequest request) {
        AuthPrincipal principal = currentPrincipal();
        Long restaurantId = RestaurantContextHolder.require().restaurantId();
        supportContactService.submit(principal.getUserId(), restaurantId, request);
        return ApiResponse.success(null, "Support request sent");
    }

    private AuthPrincipal currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new AuthenticationCredentialsNotFoundException("Authentication required");
        }
        return principal;
    }
}
