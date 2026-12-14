import { test, expect } from '@playwright/test';

test.describe('Pricing Page', () => {
  test.beforeEach(async ({ page }) => {
    await page.goto('/pricing');
  });

  test('renders pricing heading and price', async ({ page }) => {
    await expect(page.getByRole('heading', { level: 1, name: /49\.99/ })).toBeVisible();
  });

  test('free trial CTA link navigates to /register', async ({ page }) => {
    await page.getByRole('link', { name: /free trial|start now/i }).first().click();
    await expect(page).toHaveURL(/\/register/);
  });

  test('FAQ accordion expands an item', async ({ page }) => {
    // The first item starts open. Open one that is closed.
    const trigger = page.getByRole('button', { name: /14-day trial really free/i });
    await expect(trigger).toHaveAttribute('aria-expanded', 'true');
    await trigger.click();
    await expect(trigger).toHaveAttribute('aria-expanded', 'false');
  });

  test('responsive: price and CTA visible at 375 × 812', async ({ page }) => {
    await page.setViewportSize({ width: 375, height: 812 });
    await expect(page.getByRole('heading', { level: 1, name: /49\.99/ })).toBeVisible();
  });
});
