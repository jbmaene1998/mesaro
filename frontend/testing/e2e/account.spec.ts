import { test, expect } from '@playwright/test';

import { loginAs } from './helpers/auth';

const mockUser = {
  id: '1',
  name: 'Jane Manager',
  email: 'manager@example.com',
  phone: '+32 470 000 000'
};

test.describe('Account Page', () => {
  test('auth guard: unauthenticated user is redirected to /login', async ({ page }) => {
    await page.goto('/account');
    await expect(page).toHaveURL(/\/login/);
  });

  test.describe('when authenticated as manager', () => {
    test.describe.configure({ timeout: 12_000 });

    test.beforeEach(async ({ page }) => {
      await loginAs(page, 'manager');
      await page.route('**/api/auth/current-user**', route =>
        route.fulfill({ status: 200, json: { success: true, data: mockUser } })
      );
      await page.goto('/account');
    });

    test('renders My Account heading', async ({ page }) => {
      await expect(page.getByRole('heading', { name: /my account/i })).toBeVisible();
    });

    test('profile form fields are visible', async ({ page }) => {
      // Labels are visible text. They are not wired to the inputs yet (#98).
      await expect(page.getByText('Email', { exact: true })).toBeVisible();
      await expect(page.getByText('Full name', { exact: true })).toBeVisible();
      await expect(page.locator('input[type="email"]')).toBeVisible();
    });

    test('saves profile successfully', async ({ page }) => {
      await page.locator('input[placeholder="Optional"]').first().fill('Jane Updated');
      await page.getByRole('button', { name: /save profile/i }).click();
      await expect(page.getByText(/account details updated/i)).toBeVisible();
    });

    test('shows error when profile update API returns 500', async ({ page }) => {
      await page.route('**/api/auth/current-user**', route => {
        if (route.request().method() === 'PUT') {
          return route.fulfill({ status: 500 });
        }
        return route.fulfill({ status: 200, json: { success: true, data: mockUser } });
      });
      await page.locator('input[placeholder="Optional"]').first().fill('Jane Updated');
      await page.getByRole('button', { name: /save profile/i }).click();
      await expect(page.getByText(/something went wrong|error|failed/i).first()).toBeVisible();
    });

    test('shows password mismatch error', async ({ page }) => {
      const passwords = page.locator('input[type="password"]');
      await passwords.nth(0).fill('oldpass123');
      await passwords.nth(1).fill('newpass456');
      await passwords.nth(2).fill('different789');
      await expect(page.getByText(/do not match|passwords must match/i)).toBeVisible();
    });

    test('responsive: form visible at 375 × 812', async ({ page }) => {
      await page.setViewportSize({ width: 375, height: 812 });
      await expect(page.getByRole('heading', { name: /my account/i })).toBeVisible();
    });
  });
});
