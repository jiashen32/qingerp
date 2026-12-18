import request from './request'

/**
 * 采购管理接口：采购入库单、采购退货单（对应 /api/purchase/**）。
 */

/* ---------------- 采购入库单 ---------------- */

/**
 * 采购入库单分页。
 * @param {Object} params 查询参数 {status, supplierId, warehouseId, keyword, beginDate, endDate, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pagePurOrders(params) {
  return request.get('/purchase/orders', { params })
}

/**
 * 采购入库单详情（含明细与付款记录）。
 * @param {number} id 单据ID
 * @returns {Promise<Object>} 详情 VO
 */
export function getPurOrder(id) {
  return request.get(`/purchase/orders/${id}`)
}

/**
 * 新增采购入库单（草稿）。
 * @param {Object} data 保存参数
 * @returns {Promise<number>} 单据ID
 */
export function createPurOrder(data) {
  return request.post('/purchase/orders', data)
}

/**
 * 修改采购入库单（仅草稿）。
 * @param {number} id 单据ID
 * @param {Object} data 保存参数
 * @returns {Promise<void>}
 */
export function updatePurOrder(id, data) {
  return request.put(`/purchase/orders/${id}`, data)
}

/**
 * 删除采购入库单（仅草稿）。
 * @param {number} id 单据ID
 * @returns {Promise<void>}
 */
export function deletePurOrder(id) {
  return request.delete(`/purchase/orders/${id}`)
}

/**
 * 审核采购入库单。
 * @param {number} id 单据ID
 * @returns {Promise<void>}
 */
export function auditPurOrder(id) {
  return request.post(`/purchase/orders/${id}/audit`)
}

/**
 * 作废采购入库单。
 * @param {number} id 单据ID
 * @returns {Promise<void>}
 */
export function voidPurOrder(id) {
  return request.post(`/purchase/orders/${id}/void`)
}

/**
 * 获取采购入库单可退明细。
 * @param {number} id 原单ID
 * @returns {Promise<Array>} 可退明细列表
 */
export function getPurReturnable(id) {
  return request.get(`/purchase/orders/${id}/returnable`)
}

/**
 * 采购付款登记。
 * @param {number} id 采购入库单ID
 * @param {{amount: number, payDate: string, method: number, remark?: string}} data 付款参数
 * @returns {Promise<number>} 付款记录ID
 */
export function payPurOrder(id, data) {
  return request.post(`/purchase/orders/${id}/payments`, data)
}

/* ---------------- 采购退货单 ---------------- */

/**
 * 采购退货单分页。
 * @param {Object} params 查询参数 {status, supplierId, sourceOrderId, keyword, beginDate, endDate, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pagePurReturns(params) {
  return request.get('/purchase/returns', { params })
}

/**
 * 采购退货单详情（含明细）。
 * @param {number} id 退货单ID
 * @returns {Promise<Object>} 详情 VO
 */
export function getPurReturn(id) {
  return request.get(`/purchase/returns/${id}`)
}

/**
 * 新增采购退货单（草稿）。
 * @param {Object} data 保存参数
 * @returns {Promise<number>} 退货单ID
 */
export function createPurReturn(data) {
  return request.post('/purchase/returns', data)
}

/**
 * 修改采购退货单（仅草稿）。
 * @param {number} id 退货单ID
 * @param {Object} data 保存参数
 * @returns {Promise<void>}
 */
export function updatePurReturn(id, data) {
  return request.put(`/purchase/returns/${id}`, data)
}

/**
 * 删除采购退货单（仅草稿）。
 * @param {number} id 退货单ID
 * @returns {Promise<void>}
 */
export function deletePurReturn(id) {
  return request.delete(`/purchase/returns/${id}`)
}

/**
 * 审核采购退货单。
 * @param {number} id 退货单ID
 * @returns {Promise<void>}
 */
export function auditPurReturn(id) {
  return request.post(`/purchase/returns/${id}/audit`)
}

/**
 * 作废采购退货单。
 * @param {number} id 退货单ID
 * @returns {Promise<void>}
 */
export function voidPurReturn(id) {
  return request.post(`/purchase/returns/${id}/void`)
}
