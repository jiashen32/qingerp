/**
 * 08 页面截图 spec（任务 16 / 任务 18 演示素材）：
 * - 以管理员视角遍历登录页、看板、基础资料、采购、销售、库存、报表、财务、系统管理等页面
 * - 以各角色视角补充：老板看板、采购员采购入库、销售员销售出库、仓管员库存查询、403 页
 * - 输出到仓库根目录 docs/demo/screenshots/{name}.png（fullPage，禁用动画保证稳定）
 */
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { test, expect, ACCOUNTS, loginAs, waitIdle, clearLoginGuards } from './fixtures.js'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
/** 截图输出目录：frontend/e2e → ../../docs/demo/screenshots */
const SHOT_DIR = path.resolve(__dirname, '../../docs/demo/screenshots')
fs.mkdirSync(SHOT_DIR, { recursive: true })

/**
 * 等待页面稳定后截图（等待 loading 遮罩消失、图表 canvas 渲染）。
 * @param {import('@playwright/test').Page} page 页面
 * @param {string} name 文件名（不含扩展名）
 */
async function shot(page, name) {
  await page.waitForSelector('.layout, .login-page, .error-page').catch(() => {})
  await waitIdle(page).catch(() => {})
  // 给 ECharts / 过渡动画留出渲染时间
  await page.waitForTimeout(700)
  await page.screenshot({
    path: path.join(SHOT_DIR, `${name}.png`),
    fullPage: true,
    animations: 'disabled'
  })
}

/** 以某账号登录并打开目标路由，然后截图 */
async function shotAs(page, account, route, name, waitSelector) {
  await loginAs(page, account)
  await page.goto(route)
  if (waitSelector) {
    await page.waitForSelector(waitSelector, { timeout: 15_000 })
  }
  await shot(page, name)
}

test.describe('页面截图', () => {
  test('管理员视角：登录页与核心业务页面', async ({ page }) => {
    test.setTimeout(180_000)
    // 登录页（未登录状态）
    await clearLoginGuards()
    await page.goto('/login')
    await page.waitForSelector('.login-page')
    await page.waitForFunction(() => {
      const img = document.querySelector('.captcha-img')
      return img && img.getAttribute('src') && img.getAttribute('src').startsWith('data:image')
    })
    await shot(page, '01-login')

    // 管理员登录
    await loginAs(page, ACCOUNTS.admin)

    const pages = [
      ['/dashboard', '02-dashboard', '.stat-grid'],
      ['/basic/category', '03-basic-category', '.el-table'],
      ['/basic/product', '04-basic-product', '.el-table'],
      ['/basic/customer', '05-basic-customer', '.el-table'],
      ['/basic/supplier', '06-basic-supplier', '.el-table'],
      ['/basic/warehouse', '07-basic-warehouse', '.el-table'],
      ['/purchase/order', '08-purchase-order-list', '.el-table'],
      ['/purchase/order/create', '09-purchase-order-create', '.item-table'],
      ['/purchase/order/1', '10-purchase-order-detail', '.el-descriptions'],
      ['/purchase/return', '11-purchase-return', '.el-table'],
      ['/sales/order', '12-sales-order-list', '.el-table'],
      ['/sales/order/create', '13-sales-order-create', '.item-table'],
      ['/sales/order/1', '14-sales-order-detail', '.el-descriptions'],
      ['/inventory/stock', '15-inventory-stock', '.el-table'],
      ['/inventory/flow', '16-inventory-flow', '.el-table'],
      ['/inventory/adjust', '17-inventory-adjust', '.el-table'],
      ['/inventory/adjust/1', '18-inventory-adjust-detail', '.el-descriptions'],
      ['/inventory/check', '19-inventory-check', '.el-table'],
      ['/inventory/check/1', '20-inventory-check-detail', '.el-descriptions'],
      ['/inventory/transfer', '21-inventory-transfer', '.el-table'],
      ['/inventory/warning', '22-inventory-warning', '.el-table'],
      ['/report/stock-summary', '23-report-stock-summary', '.summary-row'],
      ['/report/sales', '24-report-sales', '.el-table'],
      ['/report/purchase', '25-report-purchase', '.el-table'],
      ['/report/profit', '26-report-profit', '.el-table'],
      ['/report/receivable', '27-report-receivable', '.receivable-table'],
      ['/finance/payment', '28-finance-payment', '.el-table'],
      ['/system/user', '29-system-user', '.el-table'],
      ['/system/role', '30-system-role', '.el-table'],
      ['/system/menu', '31-system-menu', '.el-table'],
      ['/system/operlog', '32-system-operlog', '.el-table'],
      ['/system/loginlog', '33-system-loginlog', '.el-table'],
      ['/profile', '34-profile', '.page-card']
    ]
    for (const [route, name, selector] of pages) {
      await page.goto(route)
      await page.waitForSelector(selector, { timeout: 15_000 }).catch(() => {})
      await shot(page, name)
    }
  })

  test('多角色视角：老板/采购员/销售员/仓管员与 403 页', async ({ page }) => {
    test.setTimeout(120_000)
    // 老板：经营看板（含图表）
    await loginAs(page, ACCOUNTS.boss)
    await page.waitForSelector('.stat-grid')
    await page.waitForSelector('.chart-row .lr-chart canvas', { timeout: 10_000 }).catch(() => {})
    await shot(page, '35-role-boss-dashboard')

    // 采购员：采购入库列表
    await clearToken(page)
    await shotAs(page, ACCOUNTS.purchaser, '/purchase/order', '36-role-purchaser-purchase')

    // 销售员：销售出库列表
    await clearToken(page)
    await shotAs(page, ACCOUNTS.sales, '/sales/order', '37-role-sales-sales')

    // 仓管员：库存查询
    await clearToken(page)
    await shotAs(page, ACCOUNTS.warehouse, '/inventory/stock', '38-role-warehouse-stock')

    // 销售员访问无权限路由 → 403 页
    await clearToken(page)
    await loginAs(page, ACCOUNTS.sales)
    await page.goto('/system/user')
    await page.waitForURL(/\/403/)
    await page.waitForSelector('.error-page')
    await shot(page, '39-error-403')
  })
})

/** 清除本地登录态（切换角色前） */
async function clearToken(page) {
  await page.goto('/login')
  await page.evaluate(() => localStorage.removeItem('lighterp_token'))
  await page.waitForSelector('.login-page')
}

/**
 * 断言截图目录至少产出了预期文件数（防静默失败）。
 */
test.describe('截图产物校验', () => {
  test('docs/demo/screenshots 下已有全部 39 张截图', async () => {
    // 该用例在截图用例之后执行（workers=1 顺序），仅做产物存在性校验
    const files = fs.readdirSync(SHOT_DIR).filter((f) => f.endsWith('.png'))
    expect(files.length).toBeGreaterThanOrEqual(39)
    // 每张图大小 > 5KB，避免空白页
    for (const f of files) {
      expect(fs.statSync(path.join(SHOT_DIR, f)).size).toBeGreaterThan(5 * 1024)
    }
  })
})
