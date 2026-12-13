package com.mesaro.integration;

import com.mesaro.restaurant.Restaurant;
import com.mesaro.security.RestaurantRole;
import com.mesaro.user.UserAccount;
import com.mesaro.user.UserAccountRepository;
import com.mesaro.user.UserRestaurant;
import com.mesaro.user.UserRestaurantRepository;

/**
 * Guest booking and restaurant-scoped writes call
 * {@code BillingService.checkBillingAccess}, which resolves the restaurant's
 * OWNER. Integration fixtures that only created a manager or no membership
 * at all hit {@code IllegalStateException: No owner found}.
 */
public final class IntegrationOwners {

    private IntegrationOwners() {
    }

    public static UserAccount attachOwner(UserAccountRepository users,
                                           UserRestaurantRepository memberships,
                                           Restaurant restaurant) {
        UserAccount owner = users.save(new UserAccount(
                "owner-" + restaurant.getId() + "-" + System.nanoTime() + "@example.com",
                "hash"));
        memberships.save(new UserRestaurant(owner, restaurant, RestaurantRole.OWNER));
        return owner;
    }
}
