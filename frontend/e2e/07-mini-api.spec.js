/**
 * 07 小程序接口 E2E（Playwright request API，经 5173 代理到 8080）：
 * - dev-login → 返回 token/roles/perms；错误密码 → 400
 * - 仓管员 dev-login → /mini/profile、/mini/home、/mini/options/*
 * - 扫码入库 /mini/scan/in → 生成已审核采购入库单 → /mini/stocks 与 PC 端 /api/inventory/stocks 库存一致增加
 * - 移动开单 /mini/sale-orders（销售员，mini:sale:create）→ 销售出库单生成 → 库存减少；销售员调 scan/out（需 mini:stock:scan）→ 403
 * - 单据列表 /mini/orders?bizGroup=… 包含新单；详情 /mini/orders/purchase/{id}
 * - 条码查询 /mini/stocks/barcode/{barcode} 存在返回商品、不存在 404
 * - 权限：销售员调用扫码入库 → 403；仓管员调用经营简报 → 403；老板调用经营简报 → 200 且字段完整
 * - 盘点单作废固定 400「盘点单不支持作废」
 */
import { request } from '@playwright/test'
import { test, expect, API_BASE, clearLoginGuards } from './fixtures.js'
import { deleteByPattern } from './redis.js'

/** 小程序"前端"与 PC 端共用同一后端，请求上下文直接走 Vite 代理 */
const BASE = API_BASE

/** 以 dev-login 获取小程序 token（mock 微信模式：wechat.mock=true） */
async function devLogin(username, password) {
  await clearLoginGuards(username)
  const ctx = await request.newContext({ baseURL: BASE })
  const res = await ctx.post('/api/mini/auth/dev-login', { data: { username, password } })
  const json = await res.json()
  return { ctx, res, json }
}

/** 带 token 的请求上下文 */
async function authed(token) {
  return request.newContext({ baseURL: BASE, extraHTTPHeaders: { Authorization: `Bearer ${token}` } })
}

/** 清理防重复提交 key（scan/in 间隔 2s 内重复会被 409） */
async function clearRepeat() {
  await deleteByPattern('lighterp:repeat:*')
}

/** 查询 PC 端库存数量（按仓库 + 商品编码） */
async function pcStock(ctx, warehouseId, skuNo) {
  const r = await ctx.get('/api/inventory/stocks', { params: { warehouseId, keyword: skuNo, pageSize: 50 } })
  const json = await r.json()
  const row = (json.data?.list || []).find((x) => x.skuNo === skuNo)
  return row ? Number(row.quantity) : 0
}

/** 查询小程序端库存数量（按仓库 + 商品编码） */
async function miniStock(ctx, warehouseId, skuNo) {
  const r = await ctx.get('/api/mini/stocks', { params: { warehouseId, keyword: skuNo, pageSize: 50 } })
  const json = await r.json()
  const row = (json.data?.list || []).find((x) => x.skuNo === skuNo)
  return row ? Number(row.quantity) : 0
}

test.describe('小程序接口跨端一致', () => {
  test('dev-login：正确账号返回 token/角色/权限，错误密码返回 400', async () => {
    const { ctx, res, json } = await devLogin('warehouse', '123456')
    expect(res.status()).toBe(200)
    expect(json.code).toBe(200)
    expect(json.data.token).toBeTruthy()
    expect(json.data.roles).toContain('WAREHOUSE')
    expect(json.data.perms).toContain('mini:stock:scan')
    expect(json.data.perms).toContain('mini:check:do')
    expect(json.data.perms).not.toContain('mini:report:view')
    await ctx.dispose()

    await clearLoginGuards('warehouse')
    const bad = await request.newContext({ baseURL: BASE })
    const r2 = await bad.post('/api/mini/auth/dev-login', { data: { username: 'warehouse', password: 'bad-pass' } })
    expect(r2.status()).toBe(400)
    await bad.dispose()
  })

  test('仓管员：profile / home / options 返回结构完整', async () => {
    const { ctx, json } = await devLogin('warehouse', '123456')
    const api = await authed(json.data.token)
    const profile = await (await api.get('/api/mini/profile')).json()
    expect(profile.code).toBe(200)
    expect(profile.data.user.username).toBe('warehouse')
    expect(profile.data.roleCodes).toContain('WAREHOUSE')
    expect(profile.data.warehouseDefaultId).toBe(1)
    expect(profile.data.warehouseDefault.name).toBe('主仓库')

    const home = await (await api.get('/api/mini/home')).json()
    expect(home.code).toBe(200)
    for (const key of ['todaySales', 'todayPurchase', 'todaySalesCount', 'todayPurchaseCount', 'warningCount', 'stockValue', 'weekTrend']) {
      expect(home.data).toHaveProperty(key)
    }
    expect(Array.isArray(home.data.weekTrend)).toBeTruthy()
    expect(home.data.weekTrend.length).toBe(7)
    expect(home.data.warningCount).toBeGreaterThanOrEqual(2)

    const whs = await (await api.get('/api/mini/options/warehouses')).json()
    expect(whs.data.length).toBeGreaterThanOrEqual(2)
    const sups = await (await api.get('/api/mini/options/suppliers', { params: { keyword: 'S001' } })).json()
    expect(sups.data[0].name).toContain('广州盛达')
    const cus = await (await api.get('/api/mini/options/customers', { params: { keyword: 'C001' } })).json()
    expect(cus.data[0].name).toContain('华润万家')
    const prods = await (await api.get('/api/mini/options/products', { params: { keyword: 'P001' } })).json()
    expect(prods.data[0].skuNo).toBe('P001')
    await api.dispose()
    await ctx.dispose()
  })

  test('扫码入库 → PC/小程序库存一致增加 → 单据列表/详情可查', async () => {
    await clearRepeat()
    const { ctx: whCtx, json: whJson } = await devLogin('warehouse', '123456')
    const wh = await authed(whJson.data.token)
    const { ctx: adminCtx, json: adminJson } = await devLogin('admin', 'admin123')
    const admin = await authed(adminJson.data.token)

    const beforePc = await pcStock(admin, 1, 'P001')
    const beforeMini = await miniStock(wh, 1, 'P001')
    expect(beforeMini).toBe(beforePc)

    const remark = `小程序扫码入库-E2E-${Date.now()}`
    const scan = await wh.post('/api/mini/scan/in', {
      data: {
        supplierId: 1,
        warehouseId: 1,
        remark,
        items: [{ productId: 1, qty: 2, price: 22 }]
      }
    })
    const scanJson = await scan.json()
    expect(scan.status()).toBe(200)
    expect(scanJson.data.orderNo).toMatch(/^CG\d+/)
    expect(scanJson.data.type).toBe('purchase')
    const orderId = scanJson.data.id

    // 两端库存一致增加 2
    expect(await pcStock(admin, 1, 'P001')).toBe(beforePc + 2)
    expect(await miniStock(wh, 1, 'P001')).toBe(beforeMini + 2)

    // 小程序单据列表（采购分组）包含该单
    const orders = await (await wh.get('/api/mini/orders', { params: { bizGroup: 'purchase', pageSize: 50 } })).json()
    expect(orders.code).toBe(200)
    const found = orders.data.list.find((o) => o.no === scanJson.data.orderNo)
    expect(found).toBeTruthy()
    expect(found.partnerName).toContain('广州盛达')
    expect(Number(found.amount)).toBe(44)
    expect(found.status).toBe(1)

    // 单据详情
    const detail = await (await wh.get(`/api/mini/orders/purchase/${orderId}`)).json()
    expect(detail.code).toBe(200)
    expect(detail.data.orderNo).toBe(scanJson.data.orderNo)
    expect(detail.data.items.length).toBe(1)
    expect(Number(detail.data.items[0].qty)).toBe(2)

    // 按条码查询
    const byBarcode = await (await wh.get('/api/mini/stocks/barcode/6900000000001')).json()
    expect(byBarcode.code).toBe(200)
    expect(byBarcode.data.skuNo).toBe('P001')
    const missing = await wh.get('/api/mini/stocks/barcode/NOT-EXIST-000')
    expect(missing.status()).toBe(404)

    await wh.dispose()
    await admin.dispose()
    await whCtx.dispose()
    await adminCtx.dispose()
  })

  test('销售员移动开单 → 销售出库单生成 → 库存减少；扫码出库需仓管权限 403', async () => {
    await clearRepeat()
    const { ctx: sCtx, json: sJson } = await devLogin('sales', '123456')
    const sales = await authed(sJson.data.token)
    const { ctx: aCtx, json: aJson } = await devLogin('admin', 'admin123')
    const admin = await authed(aJson.data.token)

    const before = await pcStock(admin, 1, 'P001')
    // 销售员仅拥有 mini:sale:create，scan/out 需 mini:stock:scan → 403
    const forbidden = await sales.post('/api/mini/scan/out', {
      data: { customerId: 1, warehouseId: 1, items: [{ productId: 1, qty: 1, price: 28 }] }
    })
    expect(forbidden.status()).toBe(403)

    // 移动开单 /mini/sale-orders
    const out = await sales.post('/api/mini/sale-orders', {
      data: {
        customerId: 1,
        warehouseId: 1,
        remark: 'E2E 移动开单',
        items: [{ productId: 1, qty: 1, price: 28 }]
      }
    })
    const outJson = await out.json()
    expect(out.status()).toBe(200)
    expect(outJson.data.orderNo).toMatch(/^XS\d+/)
    expect(outJson.data.type).toBe('sales')
    expect(await pcStock(admin, 1, 'P001')).toBe(before - 1)

    // 销售分组列表可查
    const orders = await (await sales.get('/api/mini/orders', { params: { bizGroup: 'sales', pageSize: 50 } })).json()
    expect(orders.data.list.some((o) => o.no === outJson.data.orderNo)).toBeTruthy()
    await sales.dispose()
    await admin.dispose()
    await sCtx.dispose()
    await aCtx.dispose()
  })

  test('权限隔离：销售员扫码入库 403，仓管员经营简报 403，老板简报 200', async () => {
    const { ctx: sCtx, json: sJson } = await devLogin('sales', '123456')
    const sales = await authed(sJson.data.token)
    const r1 = await sales.post('/api/mini/scan/in', {
      data: { supplierId: 1, warehouseId: 1, items: [{ productId: 1, qty: 1, price: 1 }] }
    })
    expect(r1.status()).toBe(403)
    await sales.dispose()
    await sCtx.dispose()

    const { ctx: wCtx, json: wJson } = await devLogin('warehouse', '123456')
    const wh = await authed(wJson.data.token)
    const r2 = await wh.get('/api/mini/report/brief')
    expect(r2.status()).toBe(403)
    await wh.dispose()
    await wCtx.dispose()

    const { ctx: bCtx, json: bJson } = await devLogin('boss', '123456')
    const boss = await authed(bJson.data.token)
    const brief = await (await boss.get('/api/mini/report/brief')).json()
    expect(brief.code).toBe(200)
    for (const key of ['todaySales', 'monthSales', 'monthProfit', 'stockValue', 'warningCount', 'receivableTotal', 'payableTotal']) {
      expect(brief.data).toHaveProperty(key)
    }
    // 未带 token 访问受保护接口 → 401
    const anon = await request.newContext({ baseURL: BASE })
    expect((await anon.get('/api/mini/home')).status()).toBe(401)
    expect((await anon.get('/api/mini/stocks')).status()).toBe(401)
    await anon.dispose()
    await boss.dispose()
    await bCtx.dispose()
  })

  test('盘点：创建→录实盘→审核→作废返回 400', async () => {
    await clearRepeat()
    const { ctx: wCtx, json: wJson } = await devLogin('warehouse', '123456')
    const wh = await authed(wJson.data.token)

    // 新建盘点单（门店仓，演示数据无草稿盘点单）
    const create = await wh.post('/api/mini/checks', { data: { warehouseId: 2, remark: 'E2E 小程序盘点' } })
    const createJson = await create.json()
    expect(create.status()).toBe(200)
    const checkId = createJson.data

    const detail = await (await wh.get(`/api/mini/checks/${checkId}`)).json()
    expect(detail.code).toBe(200)
    expect(detail.data.items.length).toBeGreaterThan(0)
    const first = detail.data.items[0]
    const actual = Number(first.bookQty) + 1

    const save = await wh.put(`/api/mini/checks/${checkId}/items`, {
      data: { items: [{ id: first.id, actualQty: actual }] }
    })
    expect(save.status()).toBe(200)

    await clearRepeat()
    const audit = await wh.post(`/api/mini/checks/${checkId}/audit`)
    expect(audit.status()).toBe(200)

    // 盘点单作废固定 400
    const voidRes = await wh.post(`/api/mini/orders/check/${checkId}/void`)
    const voidJson = await voidRes.json()
    expect(voidRes.status()).toBe(400)
    expect(voidJson.msg).toContain('盘点单不支持作废')

    await wh.dispose()
    await wCtx.dispose()
  })
})
