import { test, expect } from '@playwright/test';

const ADMIN_URL = process.env.ADMIN_URL || 'http://127.0.0.1:5173';
const PARTNER_URL = process.env.PARTNER_URL || 'http://127.0.0.1:5174';

const VIEWPORTS = [
  { name: '360px-mobile', width: 360, height: 800 },
  { name: '768px-tablet', width: 768, height: 1024 },
  { name: '1440px-desktop', width: 1440, height: 900 }
];

test.describe('UI-01 Responsive Zero Overflow & Two-Account Partner Isolation', () => {
  for (const vp of VIEWPORTS) {
    test(`Partner Portal renders cleanly with zero horizontal overflow at ${vp.name}`, async ({ page }) => {
      await page.setViewportSize({ width: vp.width, height: vp.height });
      await page.goto(PARTNER_URL);
      await expect(page.locator('text=EJET 渠道合伙人')).toBeVisible();

      const loginOverflow = await page.evaluate(() => document.documentElement.scrollWidth > window.innerWidth + 1);
      expect(loginOverflow).toBeFalsy();

      await page.fill('input[name="username"]', 'partner_a');
      await page.fill('input[name="password"]', 'PartnerA@2026!');
      await page.click('button[type="submit"]');
      await expect(page.locator('text=当前可提现佣金')).toBeVisible({ timeout: 10000 });

      const homeOverflow = await page.evaluate(() => document.documentElement.scrollWidth > window.innerWidth + 1);
      expect(homeOverflow).toBeFalsy();
    });
  }

  test('Partner A only sees own customers and never sees Partner B data', async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 });
    await page.goto(PARTNER_URL);
    await page.fill('input[name="username"]', 'partner_a');
    await page.fill('input[name="password"]', 'PartnerA@2026!');
    await page.click('button[type="submit"]');
    await expect(page.locator('text=当前可提现佣金')).toBeVisible({ timeout: 10000 });

    await page.click('button:has-text("客户与报备")');
    await expect(page.locator('text=华东智造科技有限公司')).toBeVisible({ timeout: 10000 });
    await expect(page.locator('text=南方能源集团信息部')).toHaveCount(0);
  });

  test('Admin console login and ledger reconciliation healthy', async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 });
    await page.goto(ADMIN_URL);
    await page.fill('input[placeholder="请输入账号"]', 'admin');
    await page.fill('input[placeholder="请输入密码"]', 'Admin@2026!');
    await page.click('button:has-text("登录管理后台")');
    await expect(page.locator('text=确认销售总额')).toBeVisible({ timeout: 10000 });

    await page.click('button:has-text("账本对账与审计")');
    await expect(page.locator('text=账本完全平衡')).toBeVisible({ timeout: 10000 });
  });
});
