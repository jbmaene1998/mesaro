import { test, expect } from '@playwright/test';

import { loginAs } from './helpers/auth';

test.describe('Go-live onboarding wizard', () => {
  test('auth guard: unauthenticated user is redirected to /login', async ({ page }) => {
    await page.goto('/onboarding');
    await expect(page).toHaveURL(/\/login/);
  });

  test.describe('when authenticated with a restaurant', () => {
    test.beforeEach(async ({ page }) => {
      await loginAs(page, 'manager');
      await page.goto('/onboarding?step=restaurant');
    });

    test('renders go-live wizard heading', async ({ page }) => {
      await expect(page.getByRole('heading', { level: 1, name: /go live with mesaro/i })).toBeVisible();
    });

    test('existing restaurant is shown instead of the create form', async ({ page }) => {
      await expect(page.getByRole('heading', { name: /your restaurant/i })).toBeVisible();
      await expect(page.getByText(/\/r\/demo-restaurant/i)).toBeVisible();
      await expect(page.getByRole('button', { name: /^continue$/i })).toBeVisible();
    });

    test('continue advances the wizard', async ({ page }) => {
      await page.getByRole('button', { name: /^continue$/i }).click();
      await expect(page).toHaveURL(/\/onboarding\?step=tables/);
    });

    test('responsive: heading visible at 375 × 812', async ({ page }) => {
      await page.setViewportSize({ width: 375, height: 812 });
      await expect(page.getByRole('heading', { level: 1, name: /go live with mesaro/i })).toBeVisible();
      await expect(page.getByRole('button', { name: /^continue$/i })).toBeVisible();
    });
  });
});
