import dayjs from 'dayjs'

/**
 * 判断值是否为空（null / undefined / 空字符串）。
 * @param {*} v 待判断值
 * @returns {boolean} 是否为空
 */
function isEmpty(v) {
  return v === null || v === undefined || v === ''
}

/**
 * 转为数字，非法值返回 null。
 * @param {*} v 输入值
 * @returns {number|null} 数值或 null
 */
function toNumber(v) {
  if (isEmpty(v)) return null
  const n = Number(v)
  return Number.isFinite(n) ? n : null
}

/**
 * 千分位金额格式化（两位小数）。
 * @param {number|string|null|undefined} v 金额
 * @returns {string} 如 1,234.50；空值返回 —
 */
export function fmtMoney(v) {
  const n = toNumber(v)
  if (n === null) return '—'
  return n.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

/**
 * 数量格式化（三位小数）。
 * @param {number|string|null|undefined} v 数量
 * @returns {string} 如 3.000；空值返回 —
 */
export function fmtQty(v) {
  const n = toNumber(v)
  if (n === null) return '—'
  return n.toFixed(3)
}

/**
 * 单价格式化（四位小数）。
 * @param {number|string|null|undefined} v 单价
 * @returns {string} 如 12.3000；空值返回 —
 */
export function fmtPrice(v) {
  const n = toNumber(v)
  if (n === null) return '—'
  return n.toFixed(4)
}

/**
 * 百分比格式化（一位小数）。
 * @param {number|string|null|undefined} v 百分数值（如 40 表示 40%）
 * @returns {string} 如 40.0%；空值返回 —
 */
export function fmtPercent(v) {
  const n = toNumber(v)
  if (n === null) return '—'
  return `${n.toFixed(1)}%`
}

/**
 * 日期时间格式化（yyyy-MM-dd HH:mm:ss）。
 * @param {string|Date|null|undefined} v 日期时间
 * @returns {string} 格式化结果；空值返回 —
 */
export function fmtDateTime(v) {
  if (isEmpty(v)) return '—'
  const d = dayjs(v)
  return d.isValid() ? d.format('YYYY-MM-DD HH:mm:ss') : String(v)
}

/**
 * 日期格式化（yyyy-MM-dd）。
 * @param {string|Date|null|undefined} v 日期
 * @returns {string} 格式化结果；空值返回 —
 */
export function fmtDate(v) {
  if (isEmpty(v)) return '—'
  const d = dayjs(v)
  return d.isValid() ? d.format('YYYY-MM-DD') : String(v)
}

/**
 * 返回本月第一天的日期字符串（yyyy-MM-dd）。
 * @returns {string} 本月 1 日
 */
export function monthStart() {
  return dayjs().startOf('month').format('YYYY-MM-DD')
}

/**
 * 返回今天的日期字符串（yyyy-MM-dd）。
 * @returns {string} 今天
 */
export function today() {
  return dayjs().format('YYYY-MM-DD')
}
