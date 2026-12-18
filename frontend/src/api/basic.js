import request from './request'

/**
 * 基础资料接口：商品分类、商品、客户、供应商、仓库、文件上传（对应 /api/basic/**）。
 */

/* ---------------- 商品分类 ---------------- */

/**
 * 分类树。
 * @returns {Promise<Array>} 分类树
 */
export function getCategoryTree() {
  return request.get('/basic/categories/tree')
}

/**
 * 分类详情。
 * @param {number} id 分类ID
 * @returns {Promise<Object>} 分类 VO
 */
export function getCategory(id) {
  return request.get(`/basic/categories/${id}`)
}

/**
 * 新增分类。
 * @param {Object} data 分类保存参数
 * @returns {Promise<number>} 新分类ID
 */
export function createCategory(data) {
  return request.post('/basic/categories', data)
}

/**
 * 修改分类。
 * @param {number} id 分类ID
 * @param {Object} data 分类保存参数
 * @returns {Promise<void>}
 */
export function updateCategory(id, data) {
  return request.put(`/basic/categories/${id}`, data)
}

/**
 * 删除分类。
 * @param {number} id 分类ID
 * @returns {Promise<void>}
 */
export function deleteCategory(id) {
  return request.delete(`/basic/categories/${id}`)
}

/**
 * 启用/停用分类。
 * @param {number} id 分类ID
 * @param {number} status 1 启用 0 停用
 * @returns {Promise<void>}
 */
export function changeCategoryStatus(id, status) {
  return request.put(`/basic/categories/${id}/status`, { status })
}

/* ---------------- 商品 ---------------- */

/**
 * 商品分页。
 * @param {Object} params 查询参数 {keyword, categoryId, status, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pageProducts(params) {
  return request.get('/basic/products', { params })
}

/**
 * 商品下拉选项（仅启用）。
 * @param {string} [keyword] 关键字
 * @returns {Promise<Array>} 商品选项
 */
export function productOptions(keyword) {
  return request.get('/basic/products/options', { params: { keyword } })
}

/**
 * 按条码查商品。
 * @param {string} barcode 条码
 * @returns {Promise<Object>} 商品 VO
 */
export function getProductByBarcode(barcode) {
  return request.get(`/basic/products/barcode/${encodeURIComponent(barcode)}`)
}

/**
 * 商品详情。
 * @param {number} id 商品ID
 * @returns {Promise<Object>} 商品 VO
 */
export function getProduct(id) {
  return request.get(`/basic/products/${id}`)
}

/**
 * 新增商品。
 * @param {Object} data 商品保存参数
 * @returns {Promise<number>} 新商品ID
 */
export function createProduct(data) {
  return request.post('/basic/products', data)
}

/**
 * 修改商品。
 * @param {number} id 商品ID
 * @param {Object} data 商品保存参数
 * @returns {Promise<void>}
 */
export function updateProduct(id, data) {
  return request.put(`/basic/products/${id}`, data)
}

/**
 * 删除商品。
 * @param {number} id 商品ID
 * @returns {Promise<void>}
 */
export function deleteProduct(id) {
  return request.delete(`/basic/products/${id}`)
}

/**
 * 启用/停用商品。
 * @param {number} id 商品ID
 * @param {number} status 1 启用 0 停用
 * @returns {Promise<void>}
 */
export function changeProductStatus(id, status) {
  return request.put(`/basic/products/${id}/status`, { status })
}

/**
 * 导入商品（Excel）。
 * @param {File} file Excel 文件
 * @returns {Promise<{successCount: number, failCount: number, errors: Array}>} 导入结果
 */
export function importProducts(file) {
  const form = new FormData()
  form.append('file', file)
  return request.post('/basic/products/import', form, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

/**
 * 导出商品（Excel，返回 Blob 响应）。
 * @returns {Promise<Object>} axios 原始响应（data 为 Blob）
 */
export function exportProducts() {
  return request.get('/basic/products/export', { responseType: 'blob' })
}

/* ---------------- 客户 ---------------- */

/**
 * 客户分页。
 * @param {Object} params 查询参数 {keyword, status, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pageCustomers(params) {
  return request.get('/basic/customers', { params })
}

/**
 * 客户下拉选项（仅启用）。
 * @param {string} [keyword] 关键字
 * @returns {Promise<Array>} 客户选项
 */
export function customerOptions(keyword) {
  return request.get('/basic/customers/options', { params: { keyword } })
}

/**
 * 客户详情。
 * @param {number} id 客户ID
 * @returns {Promise<Object>} 客户 VO
 */
export function getCustomer(id) {
  return request.get(`/basic/customers/${id}`)
}

/**
 * 新增客户。
 * @param {Object} data 客户保存参数
 * @returns {Promise<number>} 新客户ID
 */
export function createCustomer(data) {
  return request.post('/basic/customers', data)
}

/**
 * 修改客户。
 * @param {number} id 客户ID
 * @param {Object} data 客户保存参数
 * @returns {Promise<void>}
 */
export function updateCustomer(id, data) {
  return request.put(`/basic/customers/${id}`, data)
}

/**
 * 删除客户。
 * @param {number} id 客户ID
 * @returns {Promise<void>}
 */
export function deleteCustomer(id) {
  return request.delete(`/basic/customers/${id}`)
}

/**
 * 启用/停用客户。
 * @param {number} id 客户ID
 * @param {number} status 1 启用 0 停用
 * @returns {Promise<void>}
 */
export function changeCustomerStatus(id, status) {
  return request.put(`/basic/customers/${id}/status`, { status })
}

/* ---------------- 供应商 ---------------- */

/**
 * 供应商分页。
 * @param {Object} params 查询参数 {keyword, status, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pageSuppliers(params) {
  return request.get('/basic/suppliers', { params })
}

/**
 * 供应商下拉选项（仅启用）。
 * @param {string} [keyword] 关键字
 * @returns {Promise<Array>} 供应商选项
 */
export function supplierOptions(keyword) {
  return request.get('/basic/suppliers/options', { params: { keyword } })
}

/**
 * 供应商详情。
 * @param {number} id 供应商ID
 * @returns {Promise<Object>} 供应商 VO
 */
export function getSupplier(id) {
  return request.get(`/basic/suppliers/${id}`)
}

/**
 * 新增供应商。
 * @param {Object} data 供应商保存参数
 * @returns {Promise<number>} 新供应商ID
 */
export function createSupplier(data) {
  return request.post('/basic/suppliers', data)
}

/**
 * 修改供应商。
 * @param {number} id 供应商ID
 * @param {Object} data 供应商保存参数
 * @returns {Promise<void>}
 */
export function updateSupplier(id, data) {
  return request.put(`/basic/suppliers/${id}`, data)
}

/**
 * 删除供应商。
 * @param {number} id 供应商ID
 * @returns {Promise<void>}
 */
export function deleteSupplier(id) {
  return request.delete(`/basic/suppliers/${id}`)
}

/**
 * 启用/停用供应商。
 * @param {number} id 供应商ID
 * @param {number} status 1 启用 0 停用
 * @returns {Promise<void>}
 */
export function changeSupplierStatus(id, status) {
  return request.put(`/basic/suppliers/${id}/status`, { status })
}

/* ---------------- 仓库 ---------------- */

/**
 * 仓库分页。
 * @param {Object} params 查询参数 {keyword, status, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pageWarehouses(params) {
  return request.get('/basic/warehouses', { params })
}

/**
 * 仓库下拉选项。
 * @returns {Promise<Array>} 仓库选项（含 isDefault）
 */
export function warehouseOptions() {
  return request.get('/basic/warehouses/options')
}

/**
 * 仓库详情。
 * @param {number} id 仓库ID
 * @returns {Promise<Object>} 仓库 VO
 */
export function getWarehouse(id) {
  return request.get(`/basic/warehouses/${id}`)
}

/**
 * 新增仓库。
 * @param {Object} data 仓库保存参数
 * @returns {Promise<number>} 新仓库ID
 */
export function createWarehouse(data) {
  return request.post('/basic/warehouses', data)
}

/**
 * 修改仓库。
 * @param {number} id 仓库ID
 * @param {Object} data 仓库保存参数
 * @returns {Promise<void>}
 */
export function updateWarehouse(id, data) {
  return request.put(`/basic/warehouses/${id}`, data)
}

/**
 * 删除仓库。
 * @param {number} id 仓库ID
 * @returns {Promise<void>}
 */
export function deleteWarehouse(id) {
  return request.delete(`/basic/warehouses/${id}`)
}

/**
 * 启用/停用仓库。
 * @param {number} id 仓库ID
 * @param {number} status 1 启用 0 停用
 * @returns {Promise<void>}
 */
export function changeWarehouseStatus(id, status) {
  return request.put(`/basic/warehouses/${id}/status`, { status })
}

/* ---------------- 文件上传 ---------------- */

/**
 * 上传图片（jpg/png/gif/webp，≤2MB）。
 * @param {File} file 图片文件
 * @returns {Promise<{url: string}>} 上传后的访问地址
 */
export function uploadFile(file) {
  const form = new FormData()
  form.append('file', file)
  return request.post('/basic/files/upload', form, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}
