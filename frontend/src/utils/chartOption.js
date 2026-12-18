/**
 * ECharts 图表 option 构造纯函数（可单测，不依赖 DOM / echarts 实例）。
 * 约定：
 * - 金额类数值统一按 number 处理，null/undefined/非数字按 0 兜底
 * - 配色与设计变量一致：主色 #0f766e（销售额/金额）、辅色 #f59e0b（采购额）
 */

/** 主色（销售额/金额） */
const COLOR_PRIMARY = '#0f766e'

/** 辅色（采购额） */
const COLOR_SECONDARY = '#f59e0b'

/**
 * 将任意值转为有限数字，非法值返回 0。
 * @param {*} v 原始值
 * @returns {number} 数值
 */
function num(v) {
  const n = Number(v)
  return Number.isFinite(n) ? n : 0
}

/**
 * 安全转为数组。
 * @param {*} list 输入
 * @returns {Array} 数组
 */
function arr(list) {
  return Array.isArray(list) ? list : []
}

/**
 * 统一的网格配置（留出坐标轴与标签空间）。
 * @returns {Object} grid 配置
 */
function baseGrid() {
  return { left: 12, right: 16, top: 40, bottom: 8, containLabel: true }
}

/**
 * 统一提示框配置（金额类保留 2 位小数由调用方数据决定，提示框按数值展示）。
 * @returns {Object} tooltip 配置
 */
function baseTooltip() {
  return { trigger: 'axis', confine: true }
}

/**
 * 30 日趋势图 option：销售额（柱状）+ 采购额（折线）双系列。
 * @param {Array<{date: string, salesAmount: number, purchaseAmount: number}>} trend 趋势数据
 * @returns {Object} ECharts option
 */
export function toTrendOption(trend) {
  const rows = arr(trend)
  const dates = rows.map((r) => (r && r.date ? String(r.date) : ''))
  const sales = rows.map((r) => num(r && r.salesAmount))
  const purchase = rows.map((r) => num(r && r.purchaseAmount))
  return {
    color: [COLOR_PRIMARY, COLOR_SECONDARY],
    tooltip: baseTooltip(),
    legend: { data: ['销售额', '采购额'], top: 0 },
    grid: baseGrid(),
    xAxis: { type: 'category', data: dates, boundaryGap: true },
    yAxis: { type: 'value' },
    series: [
      { name: '销售额', type: 'bar', barMaxWidth: 18, data: sales },
      { name: '采购额', type: 'line', smooth: true, symbolSize: 5, data: purchase }
    ]
  }
}

/**
 * 销售 Top5 横向条形图 option：类目为商品名，数值为销售金额（保持传入顺序，自上而下）。
 * @param {Array<{productName: string, qty: number, amount: number}>} top Top 数据
 * @returns {Object} ECharts option
 */
export function toTopOption(top) {
  const rows = arr(top)
  const names = rows.map((r) => (r && r.productName ? String(r.productName) : ''))
  const amounts = rows.map((r) => num(r && r.amount))
  return {
    color: [COLOR_PRIMARY],
    tooltip: baseTooltip(),
    grid: { left: 12, right: 24, top: 12, bottom: 8, containLabel: true },
    xAxis: { type: 'value' },
    yAxis: {
      type: 'category',
      data: names,
      inverse: true,
      axisLabel: { width: 90, overflow: 'truncate' }
    },
    series: [
      { name: '销售金额', type: 'bar', barMaxWidth: 18, data: amounts, itemStyle: { borderRadius: [0, 4, 4, 0] } }
    ]
  }
}

/**
 * 按日趋势折线图 option：xAxis 类目取行 `name`（日期），series 取指定数值字段。
 * @param {Array<Object>} list 按日聚合行（NamedAmountVO 或 ProfitRowVO）
 * @param {{valueKey?: string, seriesName?: string}} [opts] 可选配置
 * @returns {Object} ECharts option
 */
export function toDailyOption(list, opts = {}) {
  const valueKey = opts.valueKey || 'amount'
  const seriesName = opts.seriesName || '金额'
  const rows = arr(list)
  const dates = rows.map((r) => (r && r.name ? String(r.name) : ''))
  const values = rows.map((r) => num(r && r[valueKey]))
  return {
    color: [COLOR_PRIMARY],
    tooltip: baseTooltip(),
    grid: baseGrid(),
    xAxis: { type: 'category', data: dates, boundaryGap: false },
    yAxis: { type: 'value' },
    series: [
      { name: seriesName, type: 'line', smooth: true, symbolSize: 5, areaStyle: { opacity: 0.08 }, data: values }
    ]
  }
}

/**
 * 报表通用纵向柱状图 option：类目取行 `name`（商品/客户/业务员），数据取指定数值字段。
 * @param {Array<Object>} rows 报表行
 * @param {{valueKey?: string, seriesName?: string}} [opts] 可选配置
 * @returns {Object} ECharts option
 */
export function toReportOption(rows, opts = {}) {
  const valueKey = opts.valueKey || 'amount'
  const seriesName = opts.seriesName || '金额'
  const list = arr(rows)
  const names = list.map((r) => (r && r.name ? String(r.name) : ''))
  const values = list.map((r) => num(r && r[valueKey]))
  return {
    color: [COLOR_PRIMARY],
    tooltip: baseTooltip(),
    grid: baseGrid(),
    xAxis: {
      type: 'category',
      data: names,
      axisLabel: { interval: 0, rotate: names.length > 6 ? 30 : 0, width: 90, overflow: 'truncate' }
    },
    yAxis: { type: 'value' },
    series: [{ name: seriesName, type: 'bar', barMaxWidth: 28, data: values, itemStyle: { borderRadius: [4, 4, 0, 0] } }]
  }
}
