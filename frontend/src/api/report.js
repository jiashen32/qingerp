import request from './request'

/**
 * 报表与看板接口（对应 /api/reports/**）。
 */

/**
 * 经营看板数据。
 * @returns {Promise<Object>} DashboardVO
 */
export function getDashboard() {
  return request.get('/reports/dashboard')
}

/**
 * 小程序经营简报。
 * @returns {Promise<Object>} BriefVO
 */
export function getBrief() {
  return request.get('/reports/brief')
}

/**
 * 进销存汇总（分页）。
 * @param {Object} params 查询参数 {beginDate, endDate, warehouseId, keyword, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number, pageNum: number, pageSize: number, summary: Object}>}
 */
export function getStockSummary(params) {
  return request.get('/reports/stock-summary', { params })
}

/**
 * 销售报表。
 * @param {Object} params 查询参数 {beginDate, endDate, groupBy, warehouseId, keyword}
 * @returns {Promise<Array>} NamedAmountVO 列表
 */
export function getSalesReport(params) {
  return request.get('/reports/sales', { params })
}

/**
 * 采购报表。
 * @param {Object} params 查询参数 {beginDate, endDate, groupBy, warehouseId, keyword}
 * @returns {Promise<Array>} NamedAmountVO 列表
 */
export function getPurchaseReport(params) {
  return request.get('/reports/purchase', { params })
}

/**
 * 毛利报表。
 * @param {Object} params 查询参数 {beginDate, endDate, groupBy, warehouseId, keyword}
 * @returns {Promise<Array>} ProfitRowVO 列表
 */
export function getProfitReport(params) {
  return request.get('/reports/profit', { params })
}

/**
 * 应收/应付汇总。
 * @param {{type: 'customer'|'supplier', keyword?: string}} params 查询参数
 * @returns {Promise<{list: Array, totalBalance: number}>}
 */
export function getReceivable(params) {
  return request.get('/reports/receivable', { params })
}

/**
 * 客户应收明细行序列。
 * @param {number} id 客户ID
 * @returns {Promise<Array>} ReceivableDetailRowVO 列表
 */
export function getCustomerReceivableDetails(id) {
  return request.get(`/reports/receivable/customer/${id}/details`)
}

/**
 * 供应商应付明细行序列。
 * @param {number} id 供应商ID
 * @returns {Promise<Array>} ReceivableDetailRowVO 列表
 */
export function getSupplierReceivableDetails(id) {
  return request.get(`/reports/receivable/supplier/${id}/details`)
}

/** 报表导出类型 → 文件名 */
export const REPORT_EXPORT_NAMES = {
  sales: '销售报表',
  purchase: '采购报表',
  profit: '毛利报表',
  'stock-summary': '进销存汇总',
  receivable: '应收应付'
}

/**
 * 导出报表（Excel，返回 Blob 响应）。
 * @param {string} report 报表类型 sales/purchase/profit/stock-summary/receivable
 * @param {Object} params 查询参数
 * @returns {Promise<Object>} axios 原始响应（data 为 Blob，headers 含 Content-Disposition）
 */
export function exportReport(report, params) {
  return request.get('/reports/export', {
    params: { ...params, report },
    responseType: 'blob'
  })
}
