/**
 * 格式化工具：直接复用 utils/logic.js 的纯函数实现，页面统一从这里引入。
 */
var logic = require('./logic')

module.exports = {
  formatMoney: logic.formatMoney,
  formatQty: logic.formatQty,
  formatPrice: logic.formatPrice,
  formatDate: logic.formatDate
}
