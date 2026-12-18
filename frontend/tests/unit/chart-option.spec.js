import { describe, it, expect } from 'vitest'
import { toTrendOption, toTopOption, toDailyOption, toReportOption } from '@/utils/chartOption'

/** 近 3 日趋势样例（看板 30 日趋势） */
const TREND = [
  { date: '2026-12-17', salesAmount: 100, purchaseAmount: 60 },
  { date: '2026-12-18', salesAmount: 0, purchaseAmount: 40 },
  { date: '2026-12-19', salesAmount: 250.5, purchaseAmount: 75 }
]

/** 按日聚合报表行（销售/采购报表 groupBy=day） */
const DAILY = [
  { name: '2026-12-17', qty: 10, amount: 100, orderCount: 1 },
  { name: '2026-12-18', qty: 0, amount: 0, orderCount: 0 },
  { name: '2026-12-19', qty: 5, amount: 250.5, orderCount: 2 }
]

describe('utils/chartOption', () => {
  it('toTrendOption 生成日期类目与销售额/采购额两条 series 数据', () => {
    const opt = toTrendOption(TREND)
    expect(opt.xAxis.data).toEqual(['2026-12-17', '2026-12-18', '2026-12-19'])
    expect(opt.series).toHaveLength(2)
    expect(opt.series[0].name).toBe('销售额')
    expect(opt.series[0].data).toEqual([100, 0, 250.5])
    expect(opt.series[1].name).toBe('采购额')
    expect(opt.series[1].data).toEqual([60, 40, 75])
  })

  it('toTrendOption 对空数组返回空类目与空数据且不抛错', () => {
    const opt = toTrendOption([])
    expect(opt.xAxis.data).toEqual([])
    expect(opt.series[0].data).toEqual([])
    expect(opt.series[1].data).toEqual([])
    expect(toTrendOption(null).xAxis.data).toEqual([])
  })

  it('toTrendOption 将 null/undefined 金额按 0 处理', () => {
    const opt = toTrendOption([{ date: '2026-12-19', salesAmount: null, purchaseAmount: undefined }])
    expect(opt.series[0].data).toEqual([0])
    expect(opt.series[1].data).toEqual([0])
  })

  it('toTopOption 生成横向条形：类目为商品名、数据为金额（保持传入顺序）', () => {
    const top = [
      { productName: '可口可乐', qty: 20, amount: 120 },
      { productName: '乐事薯片', qty: 10, amount: 80 },
      { productName: '农夫山泉', qty: 5, amount: 30 }
    ]
    const opt = toTopOption(top)
    expect(opt.xAxis.type).toBe('value')
    expect(opt.yAxis.type).toBe('category')
    expect(opt.yAxis.data).toEqual(['可口可乐', '乐事薯片', '农夫山泉'])
    expect(opt.series).toHaveLength(1)
    expect(opt.series[0].type).toBe('bar')
    expect(opt.series[0].data).toEqual([120, 80, 30])
  })

  it('toTopOption 空数组返回空图表且不抛错', () => {
    const opt = toTopOption([])
    expect(opt.yAxis.data).toEqual([])
    expect(opt.series[0].data).toEqual([])
  })

  it('toDailyOption 生成按日折线：xAxis 类目取 name、series 取 amount', () => {
    const opt = toDailyOption(DAILY)
    expect(opt.xAxis.data).toEqual(['2026-12-17', '2026-12-18', '2026-12-19'])
    expect(opt.series).toHaveLength(1)
    expect(opt.series[0].type).toBe('line')
    expect(opt.series[0].name).toBe('金额')
    expect(opt.series[0].data).toEqual([100, 0, 250.5])
  })

  it('toDailyOption 支持指定数值字段与系列名（毛利按日）', () => {
    const rows = [
      { name: '2026-12-18', profit: 30 },
      { name: '2026-12-19', profit: -5 }
    ]
    const opt = toDailyOption(rows, { valueKey: 'profit', seriesName: '毛利' })
    expect(opt.xAxis.data).toEqual(['2026-12-18', '2026-12-19'])
    expect(opt.series[0].data).toEqual([30, -5])
    expect(opt.series[0].name).toBe('毛利')
  })

  it('toDailyOption 空数组返回空类目与空数据', () => {
    const opt = toDailyOption([])
    expect(opt.xAxis.data).toEqual([])
    expect(opt.series[0].data).toEqual([])
    expect(toDailyOption(null).xAxis.data).toEqual([])
  })

  it('toReportOption 生成纵向柱状：类目取 name、数据取 amount', () => {
    const rows = [
      { name: '可口可乐', qty: 20, amount: 120 },
      { name: '乐事薯片', qty: 10, amount: 80 }
    ]
    const opt = toReportOption(rows)
    expect(opt.xAxis.data).toEqual(['可口可乐', '乐事薯片'])
    expect(opt.series[0].type).toBe('bar')
    expect(opt.series[0].data).toEqual([120, 80])
    expect(opt.series[0].name).toBe('金额')
  })

  it('toReportOption 支持指定数值字段与系列名，并对空值按 0 处理', () => {
    const rows = [
      { name: '可口可乐', profit: 30 },
      { name: '乐事薯片', profit: null }
    ]
    const opt = toReportOption(rows, { valueKey: 'profit', seriesName: '毛利' })
    expect(opt.series[0].data).toEqual([30, 0])
    expect(opt.series[0].name).toBe('毛利')
  })
})
