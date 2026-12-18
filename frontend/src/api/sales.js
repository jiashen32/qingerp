import request from './request'

/**
 * 销售管理接口：销售出库单、销售退货单（对应 /api/sales/**）。
 */

/* ---------------- 销售出库单 ---------------- */

/**
 * 销售出库单分页。
 * @param {Object} params 查询参数 {status, customerId, warehouseId, salespersonId, keyword, beginDate, endDate, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pageSalOrders(params) {
  return request.get('/sales/orders', { params })
}

/**
 * 销售出库单详情（含明细、成本与收款记录）。
 * @param {number} id 单据ID
 * @returns {Promise<Object>} 详情 VO
 */
export function getSalOrder(id) {
  return request.get(`/sales/orders/${id}`)
}

/**
 * 新增销售出库单（草稿）。
 * @param {Object} data 保存参数
 * @returns {Promise<number>} 单据ID
 */
export function createSalOrder(data) {
  return request.post('/sales/orders', data)
}

/**
 * 修改销售出库单（仅草稿）。
 * @param {number} id 单据ID
 * @param {Object} data 保存参数
 * @returns {Promise<void>}
 */
export function updateSalOrder(id, data) {
  return request.put(`/sales/orders/${id}`, data)
}

/**
 * 删除销售出库单（仅草稿）。
 * @param {number} id 单据ID
 * @returns {Promise<void>}
 */
export function deleteSalOrder(id) {
  return request.delete(`/sales/orders/${id}`)
}

/**
 * 审核销售出库单。
 * @param {number} id 单据ID
 * @returns {Promise<void>}
 */
export function auditSalOrder(id) {
  return request.post(`/sales/orders/${id}/audit`)
}

/**
 * 作废销售出库单。
 * @param {number} id 单据ID
 * @returns {Promise<void>}
 */
export function voidSalOrder(id) {
  return request.post(`/sales/orders/${id}/void`)
}

/**
 * 获取销售出库单可退明细。
 * @param {number} id 原单ID
 * @returns {Promise<Array>} 可退明细列表
 */
export function getSalReturnable(id) {
  return request.get(`/sales/orders/${id}/returnable`)
}

/**
 * 销售收款登记。
 * @param {number} id 销售出库单ID
 * @param {{amount: number, payDate: string, method: number, remark?: string}} data 收款参数
 * @returns {Promise<number>} 收款记录ID
 */
export function receiptSalOrder(id, data) {
  return request.post(`/sales/orders/${id}/receipts`, data)
}

/* ---------------- 销售退货单 ---------------- */

/**
 * 销售退货单分页。
 * @param {Object} params 查询参数 {status, customerId, sourceOrderId, keyword, beginDate, endDate, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pageSalReturns(params) {
  return request.get('/sales/returns', { params })
}

/**
 * 销售退货单详情（含明细）。
 * @param {number} id 退货单ID
 * @returns {Promise<Object>} 详情 VO
 */
export function getSalReturn(id) {
  return request.get(`/sales/returns/${id}`)
}

/**
 * 新增销售退货单（草稿）。
 * @param {Object} data 保存参数
 * @returns {Promise<number>} 退货单ID
 */
export function createSalReturn(data) {
  return request.post('/sales/returns', data)
}

/**
 * 修改销售退货单（仅草稿）。
 * @param {number} id 退货单ID
 * @param {Object} data 保存参数
 * @returns {Promise<void>}
 */
export function updateSalReturn(id, data) {
  return request.put(`/sales/returns/${id}`, data)
}

/**
 * 删除销售退货单（仅草稿）。
 * @param {number} id 退货单ID
 * @returns {Promise<void>}
 */
export function deleteSalReturn(id) {
  return request.delete(`/sales/returns/${id}`)
}

/**
 * 审核销售退货单。
 * @param {number} id 退货单ID
 * @returns {Promise<void>}
 */
export function auditSalReturn(id) {
  return request.post(`/sales/returns/${id}/audit`)
}

/**
 * 作废销售退货单。
 * @param {number} id 退货单ID
 * @returns {Promise<void>}
 */
export function voidSalReturn(id) {
  return request.post(`/sales/returns/${id}/void`)
}
