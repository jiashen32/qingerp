import request from './request'

/**
 * 系统管理接口：用户、角色、菜单、操作日志、登录日志（对应 /api/system/**）。
 */

/**
 * 用户分页列表。
 * @param {Object} params 查询参数 {keyword, status, roleId, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number, pageNum: number, pageSize: number}>}
 */
export function pageUsers(params) {
  return request.get('/system/users', { params })
}

/**
 * 用户详情。
 * @param {number} id 用户ID
 * @returns {Promise<Object>} 用户 VO
 */
export function getUser(id) {
  return request.get(`/system/users/${id}`)
}

/**
 * 新增用户。
 * @param {Object} data 用户保存参数
 * @returns {Promise<number>} 新用户ID
 */
export function createUser(data) {
  return request.post('/system/users', data)
}

/**
 * 修改用户。
 * @param {number} id 用户ID
 * @param {Object} data 用户保存参数
 * @returns {Promise<void>}
 */
export function updateUser(id, data) {
  return request.put(`/system/users/${id}`, data)
}

/**
 * 删除用户。
 * @param {number} id 用户ID
 * @returns {Promise<void>}
 */
export function deleteUser(id) {
  return request.delete(`/system/users/${id}`)
}

/**
 * 重置用户密码为 123456。
 * @param {number} id 用户ID
 * @returns {Promise<void>}
 */
export function resetUserPassword(id) {
  return request.put(`/system/users/${id}/reset-password`)
}

/**
 * 启用/停用用户。
 * @param {number} id 用户ID
 * @param {number} status 1 启用 0 停用
 * @returns {Promise<void>}
 */
export function changeUserStatus(id, status) {
  return request.put(`/system/users/${id}/status`, { status })
}

/**
 * 分配用户角色。
 * @param {number} id 用户ID
 * @param {number[]} ids 角色ID列表
 * @returns {Promise<void>}
 */
export function assignUserRoles(id, ids) {
  return request.put(`/system/users/${id}/roles`, { ids })
}

/**
 * 角色列表（全部）。
 * @returns {Promise<Array>} 角色 VO 列表
 */
export function listRoles() {
  return request.get('/system/roles')
}

/**
 * 角色详情（含 menuIds）。
 * @param {number} id 角色ID
 * @returns {Promise<Object>} 角色 VO
 */
export function getRole(id) {
  return request.get(`/system/roles/${id}`)
}

/**
 * 新增角色。
 * @param {Object} data 角色保存参数
 * @returns {Promise<number>} 新角色ID
 */
export function createRole(data) {
  return request.post('/system/roles', data)
}

/**
 * 修改角色。
 * @param {number} id 角色ID
 * @param {Object} data 角色保存参数
 * @returns {Promise<void>}
 */
export function updateRole(id, data) {
  return request.put(`/system/roles/${id}`, data)
}

/**
 * 删除角色。
 * @param {number} id 角色ID
 * @returns {Promise<void>}
 */
export function deleteRole(id) {
  return request.delete(`/system/roles/${id}`)
}

/**
 * 查询角色菜单ID。
 * @param {number} id 角色ID
 * @returns {Promise<number[]>} 菜单ID列表
 */
export function getRoleMenus(id) {
  return request.get(`/system/roles/${id}/menus`)
}

/**
 * 分配角色菜单权限。
 * @param {number} id 角色ID
 * @param {number[]} ids 菜单ID列表
 * @returns {Promise<void>}
 */
export function assignRoleMenus(id, ids) {
  return request.put(`/system/roles/${id}/menus`, { ids })
}

/**
 * 菜单树（全部）。
 * @returns {Promise<Array>} 菜单树
 */
export function getMenuTree() {
  return request.get('/system/menus/tree')
}

/**
 * 菜单详情。
 * @param {number} id 菜单ID
 * @returns {Promise<Object>} 菜单 VO
 */
export function getMenu(id) {
  return request.get(`/system/menus/${id}`)
}

/**
 * 新增菜单。
 * @param {Object} data 菜单保存参数
 * @returns {Promise<number>} 新菜单ID
 */
export function createMenu(data) {
  return request.post('/system/menus', data)
}

/**
 * 修改菜单。
 * @param {number} id 菜单ID
 * @param {Object} data 菜单保存参数
 * @returns {Promise<void>}
 */
export function updateMenu(id, data) {
  return request.put(`/system/menus/${id}`, data)
}

/**
 * 删除菜单。
 * @param {number} id 菜单ID
 * @returns {Promise<void>}
 */
export function deleteMenu(id) {
  return request.delete(`/system/menus/${id}`)
}

/**
 * 操作日志分页。
 * @param {Object} params 查询参数 {title, operName, status, beginDate, endDate, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pageOperLogs(params) {
  return request.get('/system/oper-logs', { params })
}

/**
 * 清空操作日志。
 * @returns {Promise<void>}
 */
export function clearOperLogs() {
  return request.delete('/system/oper-logs/clear')
}

/**
 * 登录日志分页。
 * @param {Object} params 查询参数 {username, status, beginDate, endDate, pageNum, pageSize}
 * @returns {Promise<{list: Array, total: number}>}
 */
export function pageLoginLogs(params) {
  return request.get('/system/login-logs', { params })
}
