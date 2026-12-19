/**
 * 05 看板与报表 E2E：
 * - 经营看板：9 张指标卡、周期图表 canvas、最近单据、预警提示卡跳转
 * - 进销存汇总：筛选、全量合计行、导出下载
 * - 销售/采购/毛利报表：分组维度切换（el-radio-group）、查询、导出下载事件（校验 xlsx 文件名与内容头）
 * - 应收应付：客户应收/供应商应付 Tab 切换、明细抽屉
 */
import fs from 'node:fs'
import { test, expect, ACCOUNTS, loginAs, waitIdle, clearRepeatKeys } from './fixtures.js'

/** 断言一次导出下载：返回下载文件名并校验是 xlsx（PK 头） */
async function expectDownload(page, clickFn, namePattern) {
  const [download] = await Promise.all([
    page.waitForEvent('download', { timeout: 15_000 }),
    clickFn()
  ])
  expect(download.suggestedFilename()).toMatch(namePattern)
  const filePath = await download.path()
  expect(filePath).toBeTruthy()
  const buf = fs.readFileSync(filePath)
  expect(buf.length).toBeGreaterThan(500)
  expect(buf.subarray(0, 2).toString('utf8')).toBe('PK')
  return download
}

test.describe('经营看板', () => {
  test.beforeEach(async ({ page }) => {
    await loginAs(page, ACCOUNTS.boss)
    expect(new URL(page.url()).pathname).toBe('/dashboard')
    await page.waitForSelector('.dashboard-page')
    await waitIdle(page)
  })

  test('看板加载 9 张指标卡、趋势图与 Top5 图表、最近单据', async ({ page }) => {
    const cards = page.locator('.stat-grid .stat-card')
    await expect(cards).toHaveCount(9)
    // 指标卡标签与数值
    for (const label of ['今日销售额', '今日采购额', '本月销售额', '本月采购额', '本月毛利', '库存总值', '库存预警', '应收余额', '应付余额']) {
      await expect(cards.filter({ hasText: label })).toHaveCount(1)
    }
    // 本月销售/库存总值/应收应付不应为占位符 —
    await expect(cards.filter({ hasText: '库存总值' }).locator('.stat-value')).not.toHaveText('—')
    await expect(cards.filter({ hasText: '本月销售额' }).locator('.stat-value')).not.toHaveText('—')
    await expect(cards.filter({ hasText: '库存预警' }).locator('.stat-value')).toContainText('项')

    // 图表：近 30 日趋势 + Top5 均有 canvas
    await expect(page.locator('.chart-row .lr-chart canvas').first()).toBeVisible({ timeout: 10_000 })
    await expect(page.locator('.chart-row .lr-chart canvas')).toHaveCount(2)
    // 最近单据表有数据
    await expect(page.locator('.recent-card .el-table__body tr').first()).toBeVisible()
  })

  test('点击库存预警指标卡跳转预警页', async ({ page }) => {
    await page.locator('.warning-card').click()
    await page.waitForURL(/\/inventory\/warning/)
    await waitIdle(page)
    await expect(page.locator('.page-card-title').first()).toContainText('库存预警')
  })
})

test.describe('报表中心', () => {
  test.beforeEach(async ({ page }) => {
    await loginAs(page, ACCOUNTS.boss)
    await waitIdle(page)
  })

  test('进销存汇总页展示合计行并支持导出下载', async ({ page }) => {
    await page.goto('/report/stock-summary')
    await waitIdle(page)
    await expect(page.locator('.page-card-title').first()).toContainText('进销存汇总')
    await expect(page.locator('.summary-row')).toContainText('期初数量')
    await expect(page.locator('.summary-row')).toContainText('期末金额')
    await expect(page.locator('.summary-row .summary-item').first()).toContainText(/\d/)
    await expect(page.locator('.el-table__body tr').first()).toBeVisible()
    await expectDownload(page, () => page.locator('.export-btn').click(), /进销存汇总.*\.xlsx$/)
    await expect(page.locator('.el-message', { hasText: '导出成功' }).last()).toBeVisible()
  })

  test('销售报表切换分组维度、查询并导出', async ({ page }) => {
    await page.goto('/report/sales')
    await waitIdle(page)
    await expect(page.locator('.page-card-title').first()).toContainText('销售报表')
    await expect(page.locator('.el-table__body tr').first()).toBeVisible()

    // 切换维度：客户
    await page.locator('.group-radio .el-radio-button', { hasText: '客户' }).click()
    await waitIdle(page)
    await expect(page.locator('.el-table__header')).toContainText('客户名称')
    await expect(page.locator('.el-table__body tr').first()).toBeVisible()

    // 切换维度：按日
    await page.locator('.group-radio .el-radio-button', { hasText: '按日' }).click()
    await waitIdle(page)
    await expect(page.locator('.el-table__header')).toContainText('日期')

    // 查询按钮刷新
    await page.locator('.search-btn').click()
    await waitIdle(page)
    await expect(page.locator('.el-table__body tr').first()).toBeVisible()

    await expectDownload(page, () => page.locator('.export-btn').click(), /销售报表.*\.xlsx$/)
  })

  test('采购报表与毛利报表加载并导出', async ({ page }) => {
    await page.goto('/report/purchase')
    await waitIdle(page)
    await expect(page.locator('.page-card-title').first()).toContainText('采购报表')
    await expect(page.locator('.el-table__body tr').first()).toBeVisible()
    await expectDownload(page, () => page.locator('.export-btn').click(), /采购报表.*\.xlsx$/)

    await page.goto('/report/profit')
    await waitIdle(page)
    await expect(page.locator('.page-card-title').first()).toContainText('毛利报表')
    await expect(page.locator('.el-table__body tr').first()).toBeVisible()
    await expect(page.locator('.group-radio .el-radio-button', { hasText: '按日' })).toBeVisible()
    await expectDownload(page, () => page.locator('.export-btn').click(), /毛利报表.*\.xlsx$/)
  })

  test('应收应付：客户应收/供应商应付 Tab 与明细抽屉', async ({ page }) => {
    await page.goto('/report/receivable')
    await waitIdle(page)
    await expect(page.locator('.page-card-title').first()).toContainText('客户应收')
    await expect(page.locator('.receivable-table .el-table__body tr').first()).toBeVisible()
    const totalText = await page.locator('.total-balance').innerText()
    expect(totalText.replace(/,/g, '')).not.toBe('0.00')
    // 打开明细抽屉
    await page.locator('.receivable-table .el-table__body tr .detail-btn').first().click()
    const drawer = page.locator('.el-drawer').last()
    await drawer.waitFor({ state: 'visible' })
    await expect(drawer.locator('.detail-table')).toBeVisible()
    await drawer.locator('.el-drawer__close-btn').click()
    await drawer.waitFor({ state: 'hidden' })

    // 切换供应商应付
    await page.locator('.receivable-tabs .el-tabs__item', { hasText: '供应商应付' }).click()
    await waitIdle(page)
    await expect(page.locator('.page-card-title').first()).toContainText('供应商应付')
    await expect(page.locator('.receivable-table .el-table__body tr').first()).toBeVisible()
    await expect(page.locator('.el-table__header')).toContainText('供应商名称')
    await expectDownload(page, () => page.locator('.export-btn').click(), /应收应付.*\.xlsx$/)
  })
})
