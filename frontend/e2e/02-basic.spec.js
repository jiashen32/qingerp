/**
 * 02 基础资料 E2E：
 * - 商品管理：新增商品 → 列表可见 → 编辑名称 → 导出（下载 .xlsx）→ 导入（上传 Excel，成功 1 条失败 1 条）
 * - 商品条码查询与分类树下拉（后端部分）
 */
import path from 'node:path'
import fs from 'node:fs'
import { test, expect, ACCOUNTS, loginAs, apiLogin, field, uniq, waitIdle, expectMessage, searchSelect } from './fixtures.js'
import { writeXlsx } from './xlsx.js'

test.describe('基础资料 - 商品管理', () => {
  test.beforeEach(async ({ page }) => {
    await loginAs(page, ACCOUNTS.admin)
    await page.goto('/basic/product')
    await page.waitForSelector('.page-card-title')
    await expect(page.locator('.page-card-title').first()).toContainText('商品管理')
    await waitIdle(page)
  })

  test('新增商品后列表可查询到并显示关键字段', async ({ page }) => {
    const sku = uniq('E2ESKU')
    const name = `E2E测试商品${sku}`
    await page.getByRole('button', { name: '新增商品' }).click()
    const dialog = page.locator('.el-dialog', { hasText: '新增商品' }).last()
    await dialog.waitFor({ state: 'visible' })
    await dialog.getByPlaceholder('如 SKU001').fill(sku)
    await dialog.getByPlaceholder('商品名称').fill(name)
    await dialog.getByPlaceholder('如 500ml').fill('500ml')
    await dialog.getByPlaceholder('如 瓶').fill('瓶')
    await dialog.getByPlaceholder('商品条码').fill(uniq('BC'))
    // 参考进价 / 参考售价（el-input-number）
    await dialog.locator('.el-input-number input').nth(0).fill('12.5')
    await dialog.locator('.el-input-number input').nth(1).fill('18.8')
    await dialog.getByRole('button', { name: '保存' }).click()
    await expectMessage(page, '新增成功')
    await dialog.waitFor({ state: 'hidden' })

    // 搜索刚新增的商品
    await page.getByPlaceholder('商品名称/编码/条码').fill(sku)
    await page.locator('.search-btn').click()
    await waitIdle(page)
    const row = page.locator('.el-table__body tr', { hasText: sku }).first()
    await expect(row).toBeVisible({ timeout: 8000 })
    await expect(row).toContainText(name)
    await expect(row).toContainText('500ml')
    await expect(row).toContainText('12.5000')
    await expect(row).toContainText('18.8000')
  })

  test('编辑商品名称并保存后列表刷新', async ({ page }) => {
    const sku = uniq('E2EEDIT')
    const name = `待编辑商品${sku}`
    const newName = `已编辑商品${sku}`
    // 先通过接口造一条商品，避免依赖上一条用例顺序
    const { ctx } = await apiLogin(ACCOUNTS.admin)
    const created = await ctx.post('/api/basic/products', {
      data: {
        skuNo: sku,
        name,
        spec: '1L',
        unit: '瓶',
        barcode: uniq('BC'),
        purchasePrice: 5,
        salePrice: 8,
        minStock: 0,
        maxStock: 0,
        status: 1
      }
    })
    expect(created.ok()).toBeTruthy()
    await ctx.dispose()

    await page.getByPlaceholder('商品名称/编码/条码').fill(sku)
    await page.locator('.search-btn').click()
    await waitIdle(page)
    const row = page.locator('.el-table__body tr', { hasText: sku }).first()
    await expect(row).toBeVisible()
    await row.getByRole('button', { name: '编辑' }).click()
    const dialog = page.locator('.el-dialog', { hasText: '编辑商品' }).last()
    await dialog.waitFor({ state: 'visible' })
    const nameInput = dialog.getByPlaceholder('商品名称')
    await expect(nameInput).toHaveValue(name)
    await nameInput.fill(newName)
    await dialog.getByRole('button', { name: '保存' }).click()
    await expectMessage(page, '修改成功')
    await dialog.waitFor({ state: 'hidden' })
    await waitIdle(page)
    await expect(page.locator('.el-table__body tr', { hasText: sku }).first()).toContainText(newName)
  })

  test('导出商品 Excel 触发浏览器下载', async ({ page }) => {
    const [download] = await Promise.all([
      page.waitForEvent('download', { timeout: 15_000 }),
      page.getByRole('button', { name: '导出' }).click()
    ])
    expect(download.suggestedFilename()).toMatch(/商品列表.*\.xlsx$/)
    const filePath = await download.path()
    expect(filePath).toBeTruthy()
    const stat = fs.statSync(filePath)
    expect(stat.size).toBeGreaterThan(1000)
    // xlsx 是 ZIP 格式，校验文件头 PK
    const head = fs.readFileSync(filePath).subarray(0, 2).toString('utf8')
    expect(head).toBe('PK')
  })

  test('导入商品 Excel 展示成功与失败明细', async ({ page }) => {
    const okSku = uniq('E2EIMP')
    const okName = `导入商品${okSku}`
    const badSku = uniq('E2EBAD')
    const xlsxPath = path.resolve(process.cwd(), '../.cache/tmp/e2e-import.xlsx')
    fs.mkdirSync(path.dirname(xlsxPath), { recursive: true })
    writeXlsx(xlsxPath, [
      ['商品编码*', '商品名称*', '分类名称', '规格', '单位', '条码', '参考进价', '参考售价', '库存下限', '库存上限', '备注'],
      [okSku, okName, '饮料酒水', '500ml', '瓶', uniq('BC'), 10, 15, 5, 50, 'E2E 导入成功行'],
      // 第二行缺商品名称 → 失败
      [badSku, '', '', '', '', '', '', '', '', '', '缺名称']
    ])

    await page.getByRole('button', { name: '导入' }).click()
    const dialog = page.locator('.el-dialog', { hasText: '导入商品' }).last()
    await dialog.waitFor({ state: 'visible' })
    // el-upload 内部的 input[type=file]
    await dialog.locator('input[type=file]').setInputFiles(xlsxPath)
    await dialog.getByRole('button', { name: '开始导入' }).click()
    const alert = dialog.locator('.import-result .el-alert')
    await expect(alert).toContainText('导入完成：成功 1 条，失败 1 条', { timeout: 10_000 })
    await expect(dialog.locator('.import-result')).toContainText('商品名称不能为空')
    await dialog.getByRole('button', { name: '关闭', exact: true }).click()
    await dialog.waitFor({ state: 'hidden' })

    // 导入成功的商品可在列表搜到
    await page.getByPlaceholder('商品名称/编码/条码').fill(okSku)
    await page.locator('.search-btn').click()
    await waitIdle(page)
    await expect(page.locator('.el-table__body tr', { hasText: okSku }).first()).toContainText(okName)
  })

  test('商品关键字模糊查询（含特殊字符不报错）', async ({ page }) => {
    // 输入 % 不应返回全表也不应 500
    await page.getByPlaceholder('商品名称/编码/条码').fill('%_E2E不存在')
    await page.locator('.search-btn').click()
    await waitIdle(page)
    await expect(page.locator('.el-table__body tr')).toHaveCount(0)
  })

  test('分类与供应商下拉选项接口可用', async ({ page }) => {
    const { ctx } = await apiLogin(ACCOUNTS.admin)
    const cat = await (await ctx.get('/api/basic/categories/tree')).json()
    expect(cat.code).toBe(200)
    expect(cat.data.length).toBeGreaterThanOrEqual(8)
    const sup = await (await ctx.get('/api/basic/suppliers/options')).json()
    expect(sup.code).toBe(200)
    expect(sup.data.length).toBeGreaterThanOrEqual(4)
    await ctx.dispose()
  })
})
