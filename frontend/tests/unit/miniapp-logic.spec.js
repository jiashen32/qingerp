import { describe, it, expect } from 'vitest'
import {
  parseScan,
  sumItems,
  buildTrendData,
  formatMoney,
  formatQty,
  formatPrice,
  formatDate,
  hasPerm,
  roleLabel,
  buildHomeEntries,
  calcDiff,
  buildOrderQuery,
  buildItemsPayload
} from '../../../miniapp/utils/logic.js'

describe('miniapp/utils/logic 扫描与商品', () => {
  it('parseScan 识别 LERP-P-{id} 商品二维码', () => {
    expect(parseScan('LERP-P-123')).toEqual({ type: 'product', productId: 123, barcode: '' })
    expect(parseScan('lerp-p-45').type).toBe('product')
    expect(parseScan('lerp-p-45').productId).toBe(45)
  })

  it('parseScan 识别普通条码', () => {
    expect(parseScan('6901234567890')).toEqual({ type: 'barcode', productId: null, barcode: '6901234567890' })
    expect(parseScan(' 6901234567890 ').barcode).toBe('6901234567890')
  })

  it('parseScan 空值或非法输入返回 invalid', () => {
    expect(parseScan('').type).toBe('invalid')
    expect(parseScan(null).type).toBe('invalid')
    expect(parseScan('LERP-P-abc').type).toBe('barcode')
    expect(parseScan('LERP-P-abc').barcode).toBe('LERP-P-abc')
  })
})

describe('miniapp/utils/logic 明细计算', () => {
  it('sumItems 汇总数量与金额（行金额 = qty × price 四舍五入 2 位）', () => {
    const items = [
      { qty: 2, price: 2.5 },
      { qty: 3, price: 0.3333 },
      { qty: 1, price: 1.005 }
    ]
    const res = sumItems(items)
    expect(res.totalQty).toBe(6)
    expect(res.totalAmount).toBeCloseTo(7.01, 2)
  })

  it('sumItems 空数组返回 0 且忽略非法值', () => {
    expect(sumItems([])).toEqual({ totalQty: 0, totalAmount: 0 })
    expect(sumItems(null)).toEqual({ totalQty: 0, totalAmount: 0 })
    const res = sumItems([{ qty: '2', price: '1.5' }, { qty: null, price: 3 }, { qty: 'abc', price: 1 }])
    expect(res.totalQty).toBe(2)
    expect(res.totalAmount).toBe(3)
  })

  it('calcDiff 计算盘点差异（实盘 − 账面）', () => {
    expect(calcDiff(12, 10)).toBe(2)
    expect(calcDiff(3, 5)).toBe(-2)
    expect(calcDiff(5, 5)).toBe(0)
    expect(calcDiff(null, 5)).toBeNull()
    expect(calcDiff('', 5)).toBeNull()
    expect(calcDiff('7.5', '5')).toBe(2.5)
  })
})

describe('miniapp/utils/logic 格式化', () => {
  it('formatMoney 千分位两位小数，空值返回 —', () => {
    expect(formatMoney(1234.5)).toBe('1,234.50')
    expect(formatMoney(0)).toBe('0.00')
    expect(formatMoney(null)).toBe('—')
    expect(formatMoney(undefined)).toBe('—')
    expect(formatMoney('abc')).toBe('—')
  })

  it('formatQty 数量三位小数', () => {
    expect(formatQty(3)).toBe('3.000')
    expect(formatQty(2.1236)).toBe('2.124')
    expect(formatQty(null)).toBe('—')
  })

  it('formatPrice 单价四位小数', () => {
    expect(formatPrice(2.5)).toBe('2.5000')
    expect(formatPrice(0)).toBe('0.0000')
    expect(formatPrice(null)).toBe('—')
    expect(formatPrice('abc')).toBe('—')
  })

  it('formatDate 支持 yyyy-MM-dd HH:mm:ss 与截断 yyyy-MM-dd', () => {
    expect(formatDate('2026-12-18 10:30:00')).toBe('2026-12-18 10:30:00')
    expect(formatDate('2026-12-18T10:30:00')).toBe('2026-12-18 10:30:00')
    expect(formatDate('2026-12-18', true)).toBe('2026-12-18')
    expect(formatDate(null)).toBe('—')
  })
})

describe('miniapp/utils/logic 权限与角色', () => {
  it('hasPerm：ADMIN 通配，其他角色按 perms 判断', () => {
    expect(hasPerm('mini:report:view', ['ADMIN'], [])).toBe(true)
    expect(hasPerm('mini:stock:scan', ['WAREHOUSE'], ['mini:stock:scan'])).toBe(true)
    expect(hasPerm('mini:stock:scan', ['SALES'], ['mini:sale:create'])).toBe(false)
    expect(hasPerm('mini:stock:scan', [], [])).toBe(false)
    expect(hasPerm('mini:stock:scan', null, null)).toBe(false)
  })

  it('roleLabel 角色编码转中文，未知角色返回编码本身', () => {
    expect(roleLabel('ADMIN')).toBe('管理员')
    expect(roleLabel('WAREHOUSE')).toBe('仓管员')
    expect(roleLabel('BOSS')).toBe('老板')
    expect(roleLabel('SALES')).toBe('销售员')
    expect(roleLabel('PURCHASER')).toBe('采购员')
    expect(roleLabel('CUSTOM')).toBe('CUSTOM')
  })

  it('buildHomeEntries 按权限过滤入口', () => {
    const worker = buildHomeEntries(['mini:stock:scan', 'mini:check:do', 'mini:order:view'])
    expect(worker.map((e) => e.key)).toEqual(['scanIn', 'scanOut', 'check', 'orders'])
    const boss = buildHomeEntries(['mini:report:view', 'mini:stock:view', 'mini:order:view'])
    expect(boss.map((e) => e.key)).toEqual(['brief', 'stock', 'warning', 'orders'])
    const sales = buildHomeEntries(['mini:sale:create', 'mini:stock:view', 'mini:order:view'])
    expect(sales.map((e) => e.key)).toEqual(['saleCreate', 'stock', 'warning', 'orders'])
    expect(buildHomeEntries([])).toEqual([])
  })
})

describe('miniapp/utils/logic 图表与提交载荷', () => {
  it('buildTrendData 将 7 日趋势转为柱状图数据（保留两位小数）', () => {
    const res = buildTrendData([
      { date: '2026-12-13', salesAmount: 100 },
      { date: '2026-12-14', salesAmount: null },
      { date: '2026-12-15', salesAmount: 250.5 }
    ])
    expect(res.map((d) => d.label)).toEqual(['12-13', '12-14', '12-15'])
    expect(res.map((d) => d.value)).toEqual([100, 0, 250.5])
    expect(Math.max(...res.map((d) => d.value))).toBe(250.5)
    expect(buildTrendData(null)).toEqual([])
  })

  it('buildOrderQuery 把 tab 与状态组装为接口参数', () => {
    expect(buildOrderQuery('purchase', null, 1, 10)).toEqual({ bizGroup: 'purchase', pageNum: 1, pageSize: 10 })
    expect(buildOrderQuery('sales', 1, 2, 20)).toEqual({ bizGroup: 'sales', status: 1, pageNum: 2, pageSize: 20 })
  })

  it('buildItemsPayload 过滤未选商品或数量 <= 0 的行并转数字', () => {
    const payload = buildItemsPayload([
      { productId: 1, qty: '2', price: '2.5000' },
      { productId: null, qty: 1, price: 1 },
      { productId: 2, qty: 0, price: 1 },
      { productId: 3, qty: '1.5', price: '' }
    ])
    expect(payload).toEqual([
      { productId: 1, qty: 2, price: 2.5 },
      { productId: 3, qty: 1.5, price: null }
    ])
  })
})
