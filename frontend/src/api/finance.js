import request from './request'

/**
 * 财务管理接口：收付款记录查询（对应 /api/finance/**）。
 */

/**
 * 收付款记录分页（按角色强制过滤：SALES 仅收款，PURCHASER 仅付款）。
 * @param {Object} params 查询参数 {type, keyword, beginDate, endDate, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pagePayments(params) {
  return request.get('/finance/payments', { params })
}

/**
 * 收付款记录详情。
 * @param {number} id 记录ID
 * @returns {Promise<Object>} 记录 VO
 */
export function getPayment(id) {
  return request.get(`/finance/payments/${id}`)
}
