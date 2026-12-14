import { test, expect } from '@playwright/test';

import { loginAs } from './helpers/auth';

test.describe('Go-live onboarding wizard', () => {
  test('auth guard: unauthenticated user is redirected to /login', async ({ page }) => {
    await page.goto('/onboarding');
    await expect(page).toHaveURL(/\/login/);
  });

  // Demo users already belong to a restaurant, and that list is inside the access token.
  // A fresh owner with zero restaurants cannot sign in until email verification.
  test.describe('when authenticated with the seeded restaurant', () => {
    test.beforeEach(async ({ page }) => {
      await loginAs(page, 'owner');
      await page.goto('/onboarding');
    });

    test('renders go-live wizard heading', async ({ page }) => {
      await expect(page.getByRole('heading', { name: /go live with mesaro/i })).toBeVisible();
    });

    test('shows the current setup step', async ({ page }) => {
      await expect(page.getByText(/step \d+ of \d+/i).first()).toBeVisible();
    });

    test('responsive: heading visible at 375 × 812', async ({ page }) => {
      await page.setViewportSize({ width: 375, height: 812 });
      await expect(page.getByRole('heading', { name: /go live with mesaro/i })).toBeVisible();
    });
  });
});
