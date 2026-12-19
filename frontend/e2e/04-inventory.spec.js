/**
 * 04 库存管理 E2E：
 * - 库存查询：关键字筛选、当前页库存金额合计、商品库存详情抽屉、跳转流水
 * - 库存调整：新建调整单（主仓库、盘盈、数量 3）→ 保存草稿 → 详情审核 → 库存增加
 * - 库存盘点：新建盘点单（门店仓）→ 录实盘数量 → 保存 → 审核 → 状态已审核
 * - 库存调拨：新建调拨单（主仓库 → 门店仓）→ 保存 → 详情审核 → 调出仓减少、调入仓增加
 * - 库存预警：缺货/积压 Tab 切换与列表展示
 */
import { test, expect, ACCOUNTS, loginAs, apiLogin, pickSelect, searchSelect, fillNumber, confirmBox, expectMessage, field, waitIdle, stockOf, clearRepeatKeys } from './fixtures.js'

test.describe('库存查询与预警', () => {
  test.beforeEach(async ({ page }) => {
    await loginAs(page, ACCOUNTS.warehouse)
    expect(new URL(page.url()).pathname).toBe('/inventory/stock')
    await waitIdle(page)
  })

  test('库存查询：关键字筛选、库存金额合计与详情抽屉', async ({ page }) => {
    await expect(page.locator('.total-stock-value')).toBeVisible()
    await page.getByPlaceholder('商品名称/编码').fill('P001')
    await page.locator('.search-btn').click()
    await waitIdle(page)
    const row = page.locator('.el-table__body tr', { hasText: 'P001' }).first()
    await expect(row).toBeVisible()
    await expect(row).toContainText('农夫山泉饮用水')
    // 打开详情抽屉
    await row.getByRole('button', { name: '详情' }).click()
    const drawer = page.locator('.el-drawer').last()
    await drawer.waitFor({ state: 'visible' })
    await expect(drawer).toContainText('库存详情')
    await expect(drawer).toContainText('各仓库存')
    await expect(drawer).toContainText('最近流水')
    // 流水按钮跳转到库存流水页并带入商品
    await page.keyboard.press('Escape')
    await page.waitForTimeout(300)
  })

  test('库存流水页带入筛选参数可展示记录', async ({ page }) => {
    await page.getByPlaceholder('商品名称/编码').fill('P001')
    await page.locator('.search-btn').click()
    await waitIdle(page)
    const row = page.locator('.el-table__body tr', { hasText: 'P001' }).first()
    await row.locator('.flow-btn').click()
    await page.waitForURL(/\/inventory\/flow/)
    expect(new URL(page.url()).searchParams.get('productId')).toBeTruthy()
    await waitIdle(page)
    await expect(page.locator('.page-card-title').first()).toContainText('库存流水')
    await expect(page.locator('.el-table__body tr').first()).toBeVisible()
  })

  test('库存预警页缺货/积压 Tab 切换展示预警商品', async ({ page }) => {
    await page.goto('/inventory/warning')
    await waitIdle(page)
    await expect(page.locator('.page-card-title').first()).toContainText('库存预警')
    // 默认缺货预警 tab：演示数据至少有 2 个缺货商品
    const lowRows = page.locator('.el-table__body tr')
    await expect(lowRows.first()).toBeVisible()
    const lowCount = await lowRows.count()
    expect(lowCount).toBeGreaterThanOrEqual(2)
    await expect(page.locator('.el-table__body tr', { hasText: '缺货' }).first()).toBeVisible()

    // 切换到积压预警
    await page.locator('.el-tabs__item', { hasText: '积压预警' }).click()
    await waitIdle(page)
    await expect(page.locator('.el-table__body tr', { hasText: '积压' }).first()).toBeVisible()

    // 全部预警
    await page.locator('.el-tabs__item', { hasText: '全部预警' }).click()
    await waitIdle(page)
    await expect(lowRows.first()).toBeVisible()
  })
})

test.describe('库存调整', () => {
  test('新建调整单→保存草稿→详情审核→库存增加', async ({ page }) => {
    await clearRepeatKeys()
    await loginAs(page, ACCOUNTS.admin)
    const { ctx } = await apiLogin(ACCOUNTS.admin)
    const before = await stockOf(ctx, 1, 'P004')

    await page.goto('/inventory/adjust')
    await waitIdle(page)
    await page.getByRole('button', { name: '新增调整单' }).click()
    await page.waitForURL(/\/inventory\/adjust\/create/)
    await waitIdle(page)

    await pickSelect(page, field(page, '仓库').locator('.el-select').first(), '主仓库')
    await page.getByPlaceholder('如 盘点差异/破损/赠品').fill('E2E 盘盈测试')
    const row = page.locator('.item-table .el-table__body tr').first()
    await row.waitFor({ state: 'visible' })
    await searchSelect(page, row.locator('.el-select').first(), 'P004')
    await fillNumber(row.locator('.qty-input'), 3)
    await page.locator('.save-btn').click()
    await page.waitForURL(/\/inventory\/adjust\/\d+$/, { timeout: 10_000 })
    await page.locator('.el-descriptions').waitFor({ state: 'visible' })
    await waitIdle(page)

    await expect(page.locator('.page-card-title').first()).toContainText('库存调整单')
    await expect(page.locator('.el-descriptions')).toContainText('草稿')
    await expect(page.locator('.el-descriptions')).toContainText('E2E 盘盈测试')
    expect(await stockOf(ctx, 1, 'P004')).toBe(before)

    await page.locator('.audit-btn').click()
    await confirmBox(page, '确定审核')
    await expectMessage(page, '审核成功')
    await waitIdle(page)
    await expect(page.locator('.el-descriptions')).toContainText('已生效')
    await expect.poll(() => stockOf(ctx, 1, 'P004'), { timeout: 8000 }).toBe(before + 3)
    await ctx.dispose()
  })
})

test.describe('库存盘点', () => {
  test('新建盘点单→录实盘数量并保存→审核→状态已审核', async ({ page }) => {
    await clearRepeatKeys()
    await loginAs(page, ACCOUNTS.warehouse)
    await waitIdle(page)
    await page.goto('/inventory/check')
    await waitIdle(page)
    await expect(page.locator('.page-card-title').first()).toContainText('库存盘点')

    // 新建盘点单：选择门店仓（主仓库已有演示草稿盘点单，不可重复创建）
    await page.getByRole('button', { name: '新建盘点单' }).click()
    const dialog = page.locator('.el-dialog', { hasText: '新建盘点单' }).last()
    await dialog.waitFor({ state: 'visible' })
    await pickSelect(page, dialog.locator('.el-form-item', { hasText: '盘点仓库' }).locator('.el-select').first(), '门店仓')
    await dialog.getByPlaceholder('备注').fill('E2E 门店仓盘点')
    await dialog.locator('.create-submit-btn').click()
    await page.waitForURL(/\/inventory\/check\/\d+$/, { timeout: 10_000 })
    await page.locator('.el-descriptions').waitFor({ state: 'visible' })
    await waitIdle(page)
    await expect(page.locator('.el-descriptions')).toContainText('草稿')

    // 录第一行实盘数量 = 账面数量 + 1，保存
    const firstRow = page.locator('.check-row').first()
    await firstRow.waitFor({ state: 'visible' })
    const bookText = await firstRow.locator('td').nth(5).innerText() // 列：# / 编码 / 名称 / 规格 / 单位 / 账面数量
    const bookQty = Number(bookText.trim())
    expect(Number.isFinite(bookQty)).toBeTruthy()
    await fillNumber(firstRow.locator('.actual-input'), bookQty + 1)
    await page.locator('.save-check-btn').click()
    await expectMessage(page, '实盘数量已保存')
    await waitIdle(page)

    // 重新加载后差异类型为盘盈
    const reloadedRow = page.locator('.check-row').first()
    await expect(reloadedRow.locator('.diff-tag')).toContainText('盘盈')
    await expect(reloadedRow.locator('.actual-input input')).toHaveValue(new RegExp(`^${bookQty + 1}\\.0+$`))

    // 审核
    await page.locator('.audit-check-btn').click()
    await confirmBox(page, '确定审核')
    await expectMessage(page, '审核成功')
    await waitIdle(page)
    await expect(page.locator('.el-descriptions')).toContainText('已审核')
    await expect(page.locator('.save-check-btn')).toHaveCount(0)
    await expect(page.locator('.audit-check-btn')).toHaveCount(0)
  })
})

test.describe('库存调拨', () => {
  test('新建调拨单（主仓库→门店仓）→审核→调出仓减少调入仓增加', async ({ page }) => {
    await clearRepeatKeys()
    await loginAs(page, ACCOUNTS.warehouse)
    await waitIdle(page)
    const { ctx } = await apiLogin(ACCOUNTS.admin)
    const beforeFrom = await stockOf(ctx, 1, 'P001')
    const beforeTo = await stockOf(ctx, 2, 'P001')

    await page.goto('/inventory/transfer')
    await waitIdle(page)
    await page.getByRole('button', { name: '新增调拨单' }).click()
    await page.waitForURL(/\/inventory\/transfer\/create/)
    await waitIdle(page)

    await pickSelect(page, field(page, '调出仓库').locator('.el-select').first(), '主仓库')
    await pickSelect(page, field(page, '调入仓库').locator('.el-select').first(), '门店仓')
    const row = page.locator('.item-table .el-table__body tr').first()
    await row.waitFor({ state: 'visible' })
    await searchSelect(page, row.locator('.el-select').first(), 'P001')
    await fillNumber(row.locator('.qty-input'), 2)
    await page.locator('.save-btn').click()
    await page.waitForURL(/\/inventory\/transfer\/\d+$/, { timeout: 10_000 })
    await page.locator('.el-descriptions').waitFor({ state: 'visible' })
    await waitIdle(page)

    await expect(page.locator('.el-descriptions')).toContainText('草稿')
    expect(await stockOf(ctx, 1, 'P001')).toBe(beforeFrom)
    expect(await stockOf(ctx, 2, 'P001')).toBe(beforeTo)

    await page.locator('.audit-btn').click()
    await confirmBox(page, '确定审核')
    await expectMessage(page, '审核成功')
    await waitIdle(page)
    await expect(page.locator('.el-descriptions')).toContainText('已生效')
    await expect.poll(() => stockOf(ctx, 1, 'P001'), { timeout: 8000 }).toBe(beforeFrom - 2)
    await expect.poll(() => stockOf(ctx, 2, 'P001'), { timeout: 8000 }).toBe(beforeTo + 2)
    await ctx.dispose()
  })
})
