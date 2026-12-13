package com.mesaro.integration;

import com.mesaro.restaurant.Restaurant;
import com.mesaro.security.RestaurantRole;
import com.mesaro.user.UserAccount;
import com.mesaro.user.UserAccountRepository;
import com.mesaro.user.UserRestaurant;
import com.mesaro.user.UserRestaurantRepository;

/**
 * Shared builders for integration fixtures.
 * <p>
 * Confirmation codes are {@code varchar(20)}. {@code System.nanoTime()} is monotonic
 * since boot, so on a GitHub-hosted runner it is long enough that
 * {@code "RES-RACE-" + nanoTime()} overflows that column.
 * Billing checks resolve the restaurant owner; a restaurant with only staff
 * or managers throws {@code No owner found}.
 */
public final class IntegrationFixtures {

    private IntegrationFixtures() {
    }

    public static String confirmationCode(String prefix) {
        String suffix = Long.toUnsignedString(System.nanoTime(), 36);
        String code = prefix + suffix;
        if (code.length() <= 20) {
            return code;
        }
        return code.substring(code.length() - 20);
    }

    public static UserAccount attachOwner(UserAccountRepository users,
                                           UserRestaurantRepository memberships,
                                           Restaurant restaurant) {
        String local = confirmationCode("o");
        UserAccount owner = users.save(new UserAccount(local + "@example.com", "hash"));
        memberships.save(new UserRestaurant(owner, restaurant, RestaurantRole.OWNER));
        return owner;
    }
}
