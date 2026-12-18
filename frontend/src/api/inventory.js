import request from './request'

/**
 * 库存管理接口：库存查询、流水、调整单、盘点单、调拨单、预警（对应 /api/inventory/**）。
 */

/* ---------------- 库存查询 ---------------- */

/**
 * 库存分页。
 * @param {Object} params 查询参数 {warehouseId, keyword, warnType, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pageStocks(params) {
  return request.get('/inventory/stocks', { params })
}

/**
 * 商品各仓库存与最近流水。
 * @param {number} productId 商品ID
 * @returns {Promise<Object>} 商品库存详情
 */
export function getProductStock(productId) {
  return request.get(`/inventory/stocks/product/${productId}`)
}

/* ---------------- 库存流水 ---------------- */

/**
 * 库存流水分页。
 * @param {Object} params 查询参数 {warehouseId, productId, bizType, beginDate, endDate, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pageFlows(params) {
  return request.get('/inventory/flows', { params })
}

/* ---------------- 库存预警 ---------------- */

/**
 * 库存预警分页（缺货 low / 积压 high）。
 * @param {Object} params 查询参数 {type: 'all'|'low'|'high', warehouseId, keyword, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pageWarnings(params) {
  return request.get('/inventory/warnings', { params })
}

/* ---------------- 库存调整单 ---------------- */

/**
 * 调整单分页。
 * @param {Object} params 查询参数 {warehouseId, status, keyword, beginDate, endDate, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pageAdjusts(params) {
  return request.get('/inventory/adjusts', { params })
}

/**
 * 调整单详情。
 * @param {number} id 调整单ID
 * @returns {Promise<Object>} 调整单 VO
 */
export function getAdjust(id) {
  return request.get(`/inventory/adjusts/${id}`)
}

/**
 * 新增调整单（草稿）。
 * @param {Object} data 保存参数
 * @returns {Promise<number>} 调整单ID
 */
export function createAdjust(data) {
  return request.post('/inventory/adjusts', data)
}

/**
 * 修改调整单（仅草稿）。
 * @param {number} id 调整单ID
 * @param {Object} data 保存参数
 * @returns {Promise<void>}
 */
export function updateAdjust(id, data) {
  return request.put(`/inventory/adjusts/${id}`, data)
}

/**
 * 删除调整单（仅草稿）。
 * @param {number} id 调整单ID
 * @returns {Promise<void>}
 */
export function deleteAdjust(id) {
  return request.delete(`/inventory/adjusts/${id}`)
}

/**
 * 审核调整单。
 * @param {number} id 调整单ID
 * @returns {Promise<void>}
 */
export function auditAdjust(id) {
  return request.post(`/inventory/adjusts/${id}/audit`)
}

/**
 * 作废调整单。
 * @param {number} id 调整单ID
 * @returns {Promise<void>}
 */
export function voidAdjust(id) {
  return request.post(`/inventory/adjusts/${id}/void`)
}

/* ---------------- 库存盘点单 ---------------- */

/**
 * 盘点单分页。
 * @param {Object} params 查询参数 {warehouseId, status, keyword, beginDate, endDate, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pageChecks(params) {
  return request.get('/inventory/checks', { params })
}

/**
 * 盘点单详情（含明细快照）。
 * @param {number} id 盘点单ID
 * @returns {Promise<Object>} 盘点单 VO
 */
export function getCheck(id) {
  return request.get(`/inventory/checks/${id}`)
}

/**
 * 新建盘点单（按仓库快照生成草稿）。
 * @param {{warehouseId: number, remark?: string}} data 创建参数
 * @returns {Promise<number>} 盘点单ID
 */
export function createCheck(data) {
  return request.post('/inventory/checks', data)
}

/**
 * 保存实盘数量。
 * @param {number} id 盘点单ID
 * @param {{items: Array<{id: number, actualQty: number}>}} data 实盘明细
 * @returns {Promise<void>}
 */
export function saveCheckItems(id, data) {
  return request.put(`/inventory/checks/${id}/items`, data)
}

/**
 * 删除盘点草稿。
 * @param {number} id 盘点单ID
 * @returns {Promise<void>}
 */
export function deleteCheck(id) {
  return request.delete(`/inventory/checks/${id}`)
}

/**
 * 审核盘点单。
 * @param {number} id 盘点单ID
 * @returns {Promise<void>}
 */
export function auditCheck(id) {
  return request.post(`/inventory/checks/${id}/audit`)
}

/**
 * 作废盘点单（后端固定返回 400「盘点单不支持作废」）。
 * @param {number} id 盘点单ID
 * @returns {Promise<void>}
 */
export function voidCheck(id) {
  return request.post(`/inventory/checks/${id}/void`)
}

/* ---------------- 库存调拨单 ---------------- */

/**
 * 调拨单分页。
 * @param {Object} params 查询参数 {warehouseId, status, keyword, beginDate, endDate, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pageTransfers(params) {
  return request.get('/inventory/transfers', { params })
}

/**
 * 调拨单详情。
 * @param {number} id 调拨单ID
 * @returns {Promise<Object>} 调拨单 VO
 */
export function getTransfer(id) {
  return request.get(`/inventory/transfers/${id}`)
}

/**
 * 新增调拨单（草稿）。
 * @param {Object} data 保存参数
 * @returns {Promise<number>} 调拨单ID
 */
export function createTransfer(data) {
  return request.post('/inventory/transfers', data)
}

/**
 * 修改调拨单（仅草稿）。
 * @param {number} id 调拨单ID
 * @param {Object} data 保存参数
 * @returns {Promise<void>}
 */
export function updateTransfer(id, data) {
  return request.put(`/inventory/transfers/${id}`, data)
}

/**
 * 删除调拨单（仅草稿）。
 * @param {number} id 调拨单ID
 * @returns {Promise<void>}
 */
export function deleteTransfer(id) {
  return request.delete(`/inventory/transfers/${id}`)
}

/**
 * 审核调拨单。
 * @param {number} id 调拨单ID
 * @returns {Promise<void>}
 */
export function auditTransfer(id) {
  return request.post(`/inventory/transfers/${id}/audit`)
}

/**
 * 作废调拨单。
 * @param {number} id 调拨单ID
 * @returns {Promise<void>}
 */
export function voidTransfer(id) {
  return request.post(`/inventory/transfers/${id}/void`)
}
