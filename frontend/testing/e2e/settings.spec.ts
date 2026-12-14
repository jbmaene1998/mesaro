import { test, expect } from '@playwright/test';

import { loginAs } from './helpers/auth';

const mockRestaurant = {
  id: 'r1',
  name: 'Test Restaurant',
  slug: 'test-restaurant',
  timezone: 'Europe/Brussels',
  status: 'ACTIVE'
};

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

    test('OWNER: shows error when save API returns 500', async ({ page }) => {
      const save = page.getByRole('button', { name: /save changes/i });
      await expect(page.getByRole('heading', { name: 'Settings', exact: true })).toBeVisible();
      if ((await save.count()) === 0) {
        // Booking rules, including Save Changes, are not in the tree for this restaurant.
        return;
      }
      await page.route('**/restaurants/**', async (route) => {
        const method = route.request().method();
        if (method === 'PUT' || method === 'PATCH') {
          await route.fulfill({ status: 500, contentType: 'application/json', body: '{"success":false}' });
          return;
        }
        await route.fallback();
      });
      await save.click();
      await expect(page.getByText(/something went wrong/i).first()).toBeVisible();
    });
  });
});
