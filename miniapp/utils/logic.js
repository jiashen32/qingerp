/**
 * 小程序纯逻辑函数（不依赖 wx API，可在 Node / vitest 中直接单测）。
 * 模块格式采用 CommonJS（module.exports / require），与微信小程序运行环境一致。
 * 约定：
 * - 所有金额两位小数、数量三位小数，空值统一返回 '—'
 * - 行金额 = qty × price 四舍五入 2 位；合计为各行金额之和
 * - 权限判断：角色含 ADMIN 通配
 */

/** 角色编码 → 中文名 */
var ROLE_LABELS = {
  ADMIN: '管理员',
  PURCHASER: '采购员',
  SALES: '销售员',
  WAREHOUSE: '仓管员',
  BOSS: '老板'
}

/** 工作台入口定义（按 perms 任意一个命中即可见） */
var HOME_ENTRIES = [
  { key: 'scanIn', label: '扫码入库', icon: 'in', path: '/pages/stock/in', perms: ['mini:stock:scan'] },
  { key: 'scanOut', label: '扫码出库', icon: 'out', path: '/pages/stock/out', perms: ['mini:stock:scan'] },
  { key: 'saleCreate', label: '移动开单', icon: 'sale', path: '/pages/sale/create', perms: ['mini:sale:create'] },
  { key: 'check', label: '库存盘点', icon: 'check', path: '/pages/check/list', perms: ['mini:check:do'] },
  { key: 'brief', label: '经营简报', icon: 'brief', path: '/pages/report/brief', perms: ['mini:report:view'] },
  { key: 'stock', label: '库存查询', icon: 'stock', path: '/pages/stock/index', perms: ['mini:stock:view'], tab: true },
  { key: 'warning', label: '库存预警', icon: 'warning', path: '/pages/stock/index?warn=1', perms: ['mini:stock:view'], tab: true },
  { key: 'orders', label: '单据', icon: 'order', path: '/pages/order/list', perms: ['mini:order:view'], tab: true }
]

/**
 * 将任意值转为数字，非法返回 null。
 * @param {*} v 原始值
 * @returns {number|null} 数值
 */
function toNum(v) {
  if (v === null || v === undefined || v === '') return null
  var n = Number(v)
  return isFinite(n) ? n : null
}

/**
 * 四舍五入保留指定小数位。
 * @param {number} n 数值
 * @param {number} digits 小数位
 * @returns {number} 结果
 */
function round(n, digits) {
  var f = Math.pow(10, digits)
  return Math.round((n + Number.EPSILON) * f) / f
}

/**
 * 扫描结果解析（支持 `LERP-P-{id}` 商品二维码与普通条码）。
 * @param {string} code 扫码内容
 * @returns {{type: 'product'|'barcode'|'invalid', productId: number|null, barcode: string}} 解析结果
 */
function parseScan(code) {
  var raw = code === null || code === undefined ? '' : String(code).trim()
  if (!raw) return { type: 'invalid', productId: null, barcode: '' }
  var m = /^lerp-p-(\d+)$/i.exec(raw)
  if (m) return { type: 'product', productId: Number(m[1]), barcode: '' }
  return { type: 'barcode', productId: null, barcode: raw }
}

/**
 * 计算单行金额（qty × price，保留 2 位）；数量或单价为空返回 null。
 * @param {{qty: *, price: *}} item 明细行
 * @returns {number|null} 行金额
 */
function lineAmount(item) {
  if (!item) return null
  var qty = toNum(item.qty)
  var price = toNum(item.price)
  if (qty === null || price === null) return null
  return round(qty * price, 2)
}

/**
 * 汇总明细数量合计与金额合计（忽略非法值）。
 * @param {Array<{qty: *, price: *}>} items 明细行数组
 * @returns {{totalQty: number, totalAmount: number}} 合计
 */
function sumItems(items) {
  var list = Array.isArray(items) ? items : []
  var totalQty = 0
  var totalAmount = 0
  for (var i = 0; i < list.length; i++) {
    var it = list[i]
    var qty = toNum(it && it.qty)
    if (qty !== null) totalQty += qty
    var amount = lineAmount(it)
    if (amount !== null) totalAmount += amount
  }
  return { totalQty: round(totalQty, 3), totalAmount: round(totalAmount, 2) }
}

/**
 * 计算盘点差异（实盘 − 账面，保留 3 位）；实盘为空返回 null。
 * @param {*} actual 实盘数量
 * @param {*} book 账面数量
 * @returns {number|null} 差异
 */
function calcDiff(actual, book) {
  var a = toNum(actual)
  if (a === null) return null
  var b = toNum(book)
  return round(a - (b === null ? 0 : b), 3)
}

/**
 * 金额格式化（千分位两位小数），空值/非法返回 '—'。
 * @param {*} v 金额
 * @returns {string} 格式化结果
 */
function formatMoney(v) {
  var n = toNum(v)
  if (n === null) return '—'
  var fixed = n.toFixed(2)
  var parts = fixed.split('.')
  parts[0] = parts[0].replace(/\B(?=(\d{3})+(?!\d))/g, ',')
  return parts.join('.')
}

/**
 * 数量格式化（三位小数），空值/非法返回 '—'。
 * @param {*} v 数量
 * @returns {string} 格式化结果
 */
function formatQty(v) {
  var n = toNum(v)
  if (n === null) return '—'
  return n.toFixed(3)
}

/**
 * 单价格式化（四位小数），空值/非法返回 '—'。
 * @param {*} v 单价
 * @returns {string} 格式化结果
 */
function formatPrice(v) {
  var n = toNum(v)
  if (n === null) return '—'
  return n.toFixed(4)
}

/**
 * 日期时间格式化：默认 `yyyy-MM-dd HH:mm:ss`，`dateOnly=true` 时输出 `yyyy-MM-dd`。
 * @param {string|Date|null|undefined} v 日期时间
 * @param {boolean} [dateOnly=false] 是否只保留日期
 * @returns {string} 格式化结果；空值返回 '—'
 */
function formatDate(v, dateOnly) {
  if (v === null || v === undefined || v === '') return '—'
  var s = String(v)
  if (dateOnly) return s.length >= 10 ? s.slice(0, 10) : s
  return s.replace('T', ' ').slice(0, 19)
}

/**
 * 权限判断：角色含 ADMIN 通配，否则判断权限码是否在 perms 中。
 * @param {string} perm 权限码
 * @param {string[]} roles 角色编码数组
 * @param {string[]} perms 权限码数组
 * @returns {boolean} 是否拥有权限
 */
function hasPerm(perm, roles, perms) {
  var roleList = Array.isArray(roles) ? roles : []
  if (roleList.indexOf('ADMIN') >= 0) return true
  var permList = Array.isArray(perms) ? perms : []
  return permList.indexOf(perm) >= 0
}

/**
 * 角色编码转中文名，未知角色原样返回。
 * @param {string} code 角色编码
 * @returns {string} 中文名
 */
function roleLabel(code) {
  return ROLE_LABELS[code] || code || ''
}

/**
 * 按权限构建工作台入口列表（保持固定顺序）。
 * @param {string[]} perms 权限码数组
 * @returns {Array<Object>} 可见入口
 */
function buildHomeEntries(perms) {
  var permList = Array.isArray(perms) ? perms : []
  var out = []
  for (var i = 0; i < HOME_ENTRIES.length; i++) {
    var e = HOME_ENTRIES[i]
    var ok = false
    for (var j = 0; j < e.perms.length; j++) {
      if (permList.indexOf(e.perms[j]) >= 0) {
        ok = true
        break
      }
    }
    if (ok) {
      out.push({
        key: e.key,
        label: e.label,
        icon: e.icon,
        path: e.path,
        perms: e.perms.slice(),
        tab: !!e.tab
      })
    }
  }
  return out
}

/**
 * 将 7 日趋势数据整理为柱状图数据（label 取 MM-DD，value 两位小数，空值按 0）。
 * @param {Array<{date: string, salesAmount: *}>} list 趋势列表
 * @returns {Array<{label: string, value: number}>} 图表数据
 */
function buildTrendData(list) {
  var rows = Array.isArray(list) ? list : []
  return rows.map(function (r) {
    var date = r && r.date ? String(r.date) : ''
    var label = date.length >= 10 ? date.slice(5, 10) : date
    var v = toNum(r && r.salesAmount)
    return { label: label, value: v === null ? 0 : round(v, 2) }
  })
}

/**
 * 组装单据列表查询参数（空状态不传）。
 * @param {string} bizGroup 单据分组 purchase/sales/stock
 * @param {number|string|null} status 状态
 * @param {number} pageNum 页码
 * @param {number} pageSize 每页条数
 * @returns {Object} 查询参数
 */
function buildOrderQuery(bizGroup, status, pageNum, pageSize) {
  var params = { bizGroup: bizGroup, pageNum: pageNum || 1, pageSize: pageSize || 10 }
  if (status !== null && status !== undefined && status !== '') params.status = Number(status)
  return params
}

/**
 * 组装提交明细：过滤未选商品或数量 <= 0 的行，数量/单价转数字。
 * @param {Array<{productId: *, qty: *, price: *}>} items 明细行
 * @returns {Array<{productId: number, qty: number, price: number|null}>} 提交载荷
 */
function buildItemsPayload(items) {
  var list = Array.isArray(items) ? items : []
  var out = []
  for (var i = 0; i < list.length; i++) {
    var it = list[i]
    if (!it || !it.productId) continue
    var qty = toNum(it.qty)
    if (qty === null || qty <= 0) continue
    var price = toNum(it.price)
    out.push({ productId: Number(it.productId), qty: round(qty, 3), price: price === null ? null : round(price, 4) })
  }
  return out
}

module.exports = {
  parseScan: parseScan,
  lineAmount: lineAmount,
  sumItems: sumItems,
  calcDiff: calcDiff,
  formatMoney: formatMoney,
  formatQty: formatQty,
  formatPrice: formatPrice,
  formatDate: formatDate,
  hasPerm: hasPerm,
  roleLabel: roleLabel,
  buildHomeEntries: buildHomeEntries,
  buildTrendData: buildTrendData,
  buildOrderQuery: buildOrderQuery,
  buildItemsPayload: buildItemsPayload
}
