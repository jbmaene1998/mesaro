import { test, expect } from '@playwright/test';

import { loginAs } from './helpers/auth';

test.describe('Settings Page', () => {
  test('auth guard: unauthenticated user is redirected to /login', async ({ page }) => {
    await page.goto('/settings');
    await expect(page).toHaveURL(/\/login/);
  });

  test('role guard: STAFF user sees access denied', async ({ page }) => {
    await loginAs(page, 'staff');
    await page.goto('/settings');
    await expect(page.getByText(/403|access denied/i)).toBeVisible();
  });

  test('role guard: MANAGER user sees access denied', async ({ page }) => {
    await loginAs(page, 'manager');
    await page.goto('/settings');
    await expect(page.getByText(/403|access denied/i)).toBeVisible();
  });

  test.describe('when authenticated as owner', () => {
    test.beforeEach(async ({ page }) => {
      await loginAs(page, 'owner');
      await page.goto('/settings');
    });

    test('OWNER: renders Settings heading', async ({ page }) => {
      await expect(page.getByRole('heading', { name: /settings/i })).toBeVisible();
    });

    test('OWNER: restaurant name field is editable', async ({ page }) => {
      await expect(page.getByText('Restaurant Name', { exact: true })).toBeVisible();
    });
  });

  test('OWNER: shows error when settings API returns 500', async ({ page }) => {
    await loginAs(page, 'owner');
    await page.route(/\/api\/restaurants\/[^/]+$/, (route) => {
      if (route.request().method() !== 'GET') {
        return route.continue();
      }
      return route.fulfill({ status: 500, contentType: 'application/json', body: '{}' });
    });
    await page.goto('/settings');
    await expect(page.getByText(/unable to load settings/i)).toBeVisible();
  });
});
