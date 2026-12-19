/**
 * 06 角色 RBAC E2E：
 * - SALES 登录：落地 /sales/order；侧边栏无「系统管理」，有「销售管理」；直接访问 /system/user → /403 页
 * - WAREHOUSE 登录：落地 /inventory/stock；侧边栏可见「库存管理」菜单与「库存盘点」「库存调拨」「库存预警」
 * - PURCHASER 登录：落地 /purchase/order；无「系统管理」
 * - BOSS 登录：落地 /dashboard；侧边栏可看报表，无「系统管理」
 * - 后端接口级越权：SALES 调 /api/system/users → 403；无 token → 401
 */
import { request } from '@playwright/test'
import { test, expect, ACCOUNTS, LANDING, loginAs, apiLogin, waitIdle } from './fixtures.js'

/** 断言侧边栏菜单包含/不包含指定文本 */
async function expectMenu(page, text, present = true) {
  const item = page.locator('.sidebar-menu').getByText(text, { exact: true }).first()
  if (present) {
    // 目录需展开后才可见子菜单；先展开所有折叠的目录
    await expandAllDirs(page)
    await expect(item).toBeVisible()
  } else {
    await expect(page.locator('.sidebar-menu').getByText(text, { exact: true })).toHaveCount(0)
  }
}

/** 展开侧边栏所有折叠的 el-sub-menu */
async function expandAllDirs(page) {
  const titles = page.locator('.sidebar-menu .el-sub-menu__title:not(.is-opened)')
  const n = await titles.count()
  for (let i = 0; i < n; i++) {
    const t = titles.nth(i)
    const expanded = await t.evaluate((el) => el.parentElement?.classList.contains('is-opened'))
    if (!expanded) {
      await t.click()
      await page.waitForTimeout(150)
    }
  }
}

test.describe('角色 RBAC', () => {
  test('SALES：看不到系统管理，访问 /system/user 跳 403', async ({ page }) => {
    await loginAs(page, ACCOUNTS.sales)
    expect(new URL(page.url()).pathname).toBe(LANDING.sales)
    await waitIdle(page)
    await expectMenu(page, '系统管理', false)
    await expectMenu(page, '销售管理', true)

    // 直接访问无权限路由 → 403 页
    await page.goto('/system/user')
    await page.waitForURL(/\/403/)
    await expect(page.locator('.error-code')).toHaveText('403')
    await expect(page.locator('.error-title')).toHaveText('无访问权限')
    await expect(page.locator('.sidebar-menu').getByText('系统管理', { exact: true })).toHaveCount(0)
  })

  test('WAREHOUSE：看到库存管理菜单，访问系统页 → 403', async ({ page }) => {
    await loginAs(page, ACCOUNTS.warehouse)
    expect(new URL(page.url()).pathname).toBe(LANDING.warehouse)
    await waitIdle(page)
    await expect(page.locator('.page-card-title').first()).toContainText('库存查询')
    await expectMenu(page, '库存管理', true)
    await expandAllDirs(page)
    await expect(page.locator('.sidebar-menu').getByText('库存盘点', { exact: true })).toBeVisible()
    await expect(page.locator('.sidebar-menu').getByText('库存调拨', { exact: true })).toBeVisible()
    await expect(page.locator('.sidebar-menu').getByText('库存预警', { exact: true })).toBeVisible()
    await expect(page.locator('.sidebar-menu').getByText('系统管理', { exact: true })).toHaveCount(0)

    // 无权限路由
    await page.goto('/system/role')
    await page.waitForURL(/\/403/)
    await expect(page.locator('.error-code')).toHaveText('403')
  })

  test('PURCHASER：落地采购入库，无系统管理，访问采购退货有权限', async ({ page }) => {
    await loginAs(page, ACCOUNTS.purchaser)
    expect(new URL(page.url()).pathname).toBe(LANDING.purchaser)
    await waitIdle(page)
    await expect(page.locator('.page-card-title').first()).toContainText('采购入库')
    await expectMenu(page, '采购管理', true)
    await expandAllDirs(page)
    await expect(page.locator('.sidebar-menu').getByText('采购退货', { exact: true })).toBeVisible()
    await expect(page.locator('.sidebar-menu').getByText('系统管理', { exact: true })).toHaveCount(0)
    // 直接访问销售出库（无权限）→ 403
    await page.goto('/sales/order')
    await page.waitForURL(/\/403/)
  })

  test('BOSS：落地看板，可见报表中心，无系统管理', async ({ page }) => {
    await loginAs(page, ACCOUNTS.boss)
    expect(new URL(page.url()).pathname).toBe(LANDING.boss)
    await waitIdle(page)
    await expect(page.locator('.dashboard-page')).toBeVisible()
    await expectMenu(page, '报表中心', true)
    await expectMenu(page, '系统管理', false)
    await page.goto('/system/user')
    await page.waitForURL(/\/403/)
  })

  test('管理员可见系统管理菜单并能打开用户管理页', async ({ page }) => {
    await loginAs(page, ACCOUNTS.admin)
    await expectMenu(page, '系统管理', true)
    await page.goto('/system/user')
    await waitIdle(page)
    await expect(page.locator('.page-card-title').first()).toContainText('用户管理')
    await expect(page.locator('.el-table__body tr').first()).toBeVisible()
  })

  test('接口级越权与未认证访问被拒绝', async () => {
    // 无 token 访问受保护接口 → 401
    const anon = await request.newContext({ baseURL: 'http://localhost:5173' })
    const r1 = await anon.get('/api/system/users')
    expect(r1.status()).toBe(401)
    const r0 = await anon.get('/api/reports/dashboard')
    expect(r0.status()).toBe(401)
    await anon.dispose()

    // SALES 访问系统管理接口 → 403
    const { ctx: sales } = await apiLogin(ACCOUNTS.sales)
    const r2 = await sales.get('/api/system/users')
    expect(r2.status()).toBe(403)
    // SALES 访问采购入库接口（无权限）→ 403
    const r3 = await sales.get('/api/purchase/orders')
    expect(r3.status()).toBe(403)
    // SALES 可以访问销售订单接口 → 200
    const r4 = await sales.get('/api/sales/orders')
    expect(r4.status()).toBe(200)
    await sales.dispose()

    // WAREHOUSE 访问采购新增接口（无权限）→ 403
    const { ctx: wh } = await apiLogin(ACCOUNTS.warehouse)
    const r5 = await wh.post('/api/purchase/orders', {
      data: {
        supplierId: 1,
        warehouseId: 1,
        orderDate: '2026-12-19',
        items: [{ productId: 1, qty: 1, price: 1 }]
      }
    })
    expect(r5.status()).toBe(403)
    await wh.dispose()
  })
})
