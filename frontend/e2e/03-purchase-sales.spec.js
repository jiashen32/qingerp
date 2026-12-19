/**
 * 03 采购销售 E2E：
 * - 采购入库：新建（选供应商、仓库、商品、数量、单价）→ 保存草稿 → 详情审核 → 库存增加 → 付款
 * - 销售出库：新建（选客户、仓库、商品、数量、单价）→ 保存草稿 → 详情审核 → 库存减少 → 收款
 * - 均通过后端 API 查询库存数量核对审核前后变化（跨接口一致）
 */
import { test, expect, ACCOUNTS, loginAs, apiLogin, pickSelect, searchSelect, fillNumber, confirmBox, expectMessage, field, waitIdle, stockOf, clearRepeatKeys } from './fixtures.js'

/** 演示数据：主仓库（仓库 ID 1）、供应商 S001、客户 C001、商品 P001/P002 */
const WH_MAIN = 1
const SUPPLIER = 'S001'
const CUSTOMER = 'C001'

/** 在新建采购/销售单表单中填写一张单据：往来单位、仓库、商品、数量、单价 */
async function fillOrderForm(page, { partnerLabel, partnerKeyword, productKeyword, qty, price }) {
  // 往来单位（供应商/客户）远程搜索选择
  const partnerItem = field(page, partnerLabel)
  await searchSelect(page, partnerItem.locator('.el-select').first(), partnerKeyword)
  // 仓库（默认仓库排最前，按文本选主仓库）
  const whItem = field(page, partnerLabel === '供应商' ? '入库仓库' : '出库仓库')
  await pickSelect(page, whItem.locator('.el-select').first(), '主仓库')
  // 商品明细第一行
  const row = page.locator('.item-table .el-table__body tr').first()
  await row.waitFor({ state: 'visible' })
  await searchSelect(page, row.locator('.el-select').first(), productKeyword)
  await fillNumber(row.locator('.qty-input'), qty)
  await fillNumber(row.locator('.price-input'), price)
  await page.locator('.save-btn').click()
  // 保存成功后跳转详情页（路由变化 + 详情页描述区渲染完成，避开 transition out-in 的中间态）
  await page.waitForURL(/\/\d+$/, { timeout: 10_000 })
  await page.locator('.el-descriptions').waitFor({ state: 'visible', timeout: 10_000 })
  await waitIdle(page)
}

test.describe('采购入库全链路', () => {
  test('管理员登录后新建采购入库单→审核→库存增加→付款', async ({ page }) => {
    await clearRepeatKeys()
    await loginAs(page, ACCOUNTS.admin)
    const { ctx } = await apiLogin(ACCOUNTS.admin)
    const before = await stockOf(ctx, WH_MAIN, 'P001')

    await page.goto('/purchase/order')
    await waitIdle(page)
    await page.getByRole('button', { name: '新增采购入库单' }).click()
    await page.waitForURL(/\/purchase\/order\/create/)
    await waitIdle(page)
    await fillOrderForm(page, { partnerLabel: '供应商', partnerKeyword: SUPPLIER, productKeyword: 'P001', qty: 5, price: 22 })

    // 详情页：草稿状态、金额 = 5 * 22 = 110
    await expect(page.locator('.page-card-title').first()).toContainText('采购入库单')
    await expect(page.locator('.el-descriptions')).toContainText('草稿')
    await expect(page.locator('.el-descriptions')).toContainText('110.00')
    const orderNo = (await page.locator('.page-card-title').first().innerText()).replace(/^.*采购入库单\s*/, '').trim()
    expect(orderNo).toMatch(/^CG\d+/)

    // 审核（草稿时库存未变）
    expect(await stockOf(ctx, WH_MAIN, 'P001')).toBe(before)
    await page.locator('.audit-btn').click()
    await confirmBox(page, '确定审核')
    await expectMessage(page, '审核成功')
    await waitIdle(page)
    await expect(page.locator('.el-descriptions')).toContainText('已入库')

    // 审核后库存增加 5
    await expect.poll(() => stockOf(ctx, WH_MAIN, 'P001'), { timeout: 8000 }).toBe(before + 5)

    // 付款（默认金额 = 未付 110）
    await page.locator('.pay-btn').click()
    const dialog = page.locator('.el-dialog', { hasText: '登记付款' }).last()
    await dialog.waitFor({ state: 'visible' })
    await expect(dialog.locator('.pay-amount input')).toHaveValue('110.00')
    await dialog.locator('.pay-submit-btn').click()
    await expectMessage(page, '付款登记成功')
    await dialog.waitFor({ state: 'hidden' })
    await waitIdle(page)

    // 详情页付款记录出现，已付金额 110
    await expect(page.locator('.el-descriptions')).toContainText('110.00')
    await expect(page.locator('.el-table', { hasText: '付款单号' }).locator('.el-table__body tr')).toHaveCount(1)
    await ctx.dispose()
  })

  test('采购入库单列表显示新单并可查看详情、作废草稿', async ({ page }) => {
    await clearRepeatKeys()
    await loginAs(page, ACCOUNTS.purchaser)
    expect(new URL(page.url()).pathname).toBe('/purchase/order')
    await waitIdle(page)
    await expect(page.locator('.page-card-title').first()).toContainText('采购入库')

    // 新建草稿（不保存到库存），然后删除草稿
    await page.getByRole('button', { name: '新增采购入库单' }).click()
    await page.waitForURL(/\/purchase\/order\/create/)
    await waitIdle(page)
    await fillOrderForm(page, { partnerLabel: '供应商', partnerKeyword: SUPPLIER, productKeyword: 'P002', qty: 2, price: 39.5 })
    const orderNo = (await page.locator('.page-card-title').first().innerText()).replace(/^.*采购入库单\s*/, '').trim()

    // 返回列表搜索该单
    await page.getByRole('button', { name: '返回列表' }).click()
    await page.waitForURL(/\/purchase\/order$/)
    await waitIdle(page)
    await page.getByPlaceholder('单号/供应商').fill(orderNo)
    await page.locator('.search-btn').click()
    await waitIdle(page)
    const row = page.locator('.el-table__body tr', { hasText: orderNo }).first()
    await expect(row).toBeVisible()
    await expect(row).toContainText('草稿')
    await expect(row).toContainText('79.00')

    // 删除草稿（确认按钮文案：确定删除）
    await row.locator('.del-btn').click()
    await confirmBox(page, '确定删除')
    await expectMessage(page, '删除成功')
    await waitIdle(page)
    await expect(page.locator('.el-table__body tr', { hasText: orderNo })).toHaveCount(0)
  })
})

test.describe('销售出库全链路', () => {
  test('销售员登录后新建销售出库单→审核→库存减少→收款', async ({ page }) => {
    await clearRepeatKeys()
    await loginAs(page, ACCOUNTS.sales)
    expect(new URL(page.url()).pathname).toBe('/sales/order')
    await waitIdle(page)
    const { ctx } = await apiLogin(ACCOUNTS.admin)
    const before = await stockOf(ctx, WH_MAIN, 'P001')

    await page.getByRole('button', { name: '新增销售出库单' }).click()
    await page.waitForURL(/\/sales\/order\/create/)
    await waitIdle(page)
    await fillOrderForm(page, { partnerLabel: '客户', partnerKeyword: CUSTOMER, productKeyword: 'P001', qty: 3, price: 28 })

    await expect(page.locator('.page-card-title').first()).toContainText('销售出库单')
    await expect(page.locator('.el-descriptions')).toContainText('草稿')
    await expect(page.locator('.el-descriptions')).toContainText('84.00')
    // 草稿审核前库存不变
    expect(await stockOf(ctx, WH_MAIN, 'P001')).toBe(before)

    await page.locator('.audit-btn').click()
    await confirmBox(page, '确定审核')
    await expectMessage(page, '审核成功')
    await waitIdle(page)
    await expect(page.locator('.el-descriptions')).toContainText('已出库')
    // 审核后库存减少 3
    await expect.poll(() => stockOf(ctx, WH_MAIN, 'P001'), { timeout: 8000 }).toBe(before - 3)

    // 收款
    await page.locator('.receipt-btn').click()
    const dialog = page.locator('.el-dialog', { hasText: '登记收款' }).last()
    await dialog.waitFor({ state: 'visible' })
    await expect(dialog.locator('.pay-amount input')).toHaveValue('84.00')
    await dialog.locator('.pay-submit-btn').click()
    await expectMessage(page, '收款登记成功')
    await dialog.waitFor({ state: 'hidden' })
    await waitIdle(page)
    await expect(page.locator('.el-table', { hasText: '收款单号' }).locator('.el-table__body tr')).toHaveCount(1)
    await expect(page.locator('.el-descriptions')).toContainText('84.00')
    await ctx.dispose()
  })

  test('销售出库单审核后作废回补库存', async ({ page }) => {
    await clearRepeatKeys()
    await loginAs(page, ACCOUNTS.sales)
    await waitIdle(page)
    const { ctx } = await apiLogin(ACCOUNTS.admin)
    const before = await stockOf(ctx, WH_MAIN, 'P003')

    await page.getByRole('button', { name: '新增销售出库单' }).click()
    await page.waitForURL(/\/sales\/order\/create/)
    await waitIdle(page)
    await fillOrderForm(page, { partnerLabel: '客户', partnerKeyword: CUSTOMER, productKeyword: 'P003', qty: 1, price: 36 })
    await page.locator('.audit-btn').click()
    await confirmBox(page, '确定审核')
    await expectMessage(page, '审核成功')
    await waitIdle(page)
    await expect.poll(() => stockOf(ctx, WH_MAIN, 'P003'), { timeout: 8000 }).toBe(before - 1)

    await page.locator('.void-btn').click()
    await confirmBox(page, '确定作废')
    await expectMessage(page, '作废成功')
    await waitIdle(page)
    await expect(page.locator('.el-descriptions')).toContainText('已作废')
    await expect.poll(() => stockOf(ctx, WH_MAIN, 'P003'), { timeout: 8000 }).toBe(before)
    await ctx.dispose()
  })
})
