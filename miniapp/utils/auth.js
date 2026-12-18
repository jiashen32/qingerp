/**
 * 登录态本地存储：token、用户信息、角色与权限。
 * 统一使用 wx.getStorageSync / wx.setStorageSync 同步读写。
 */

var TOKEN_KEY = 'lighterp_token'
var USER_KEY = 'lighterp_user'
var ROLES_KEY = 'lighterp_roles'
var PERMS_KEY = 'lighterp_perms'
var DEVICE_KEY = 'lighterp_device_id'

/**
 * 读取本地 token。
 * @returns {string} token，未登录返回空串
 */
function getToken() {
  return wx.getStorageSync(TOKEN_KEY) || ''
}

/**
 * 保存 token。
 * @param {string} token 令牌
 */
function setToken(token) {
  wx.setStorageSync(TOKEN_KEY, token || '')
}

/**
 * 清除 token。
 */
function clearToken() {
  wx.removeStorageSync(TOKEN_KEY)
}

/**
 * 读取当前用户信息。
 * @returns {Object|null} 用户信息
 */
function getUser() {
  return wx.getStorageSync(USER_KEY) || null
}

/**
 * 保存当前用户信息。
 * @param {Object|null} user 用户信息
 */
function setUser(user) {
  wx.setStorageSync(USER_KEY, user || null)
}

/**
 * 读取角色编码列表。
 * @returns {string[]} 角色数组
 */
function getRoles() {
  var roles = wx.getStorageSync(ROLES_KEY)
  return Array.isArray(roles) ? roles : []
}

/**
 * 读取权限码列表。
 * @returns {string[]} 权限数组
 */
function getPerms() {
  var perms = wx.getStorageSync(PERMS_KEY)
  return Array.isArray(perms) ? perms : []
}

/**
 * 一次性保存登录结果（token / user / roles / perms）。
 * @param {{token: string, user?: Object, roles?: string[], perms?: string[]}} data 登录返回数据
 */
function saveAuth(data) {
  var d = data || {}
  setToken(d.token)
  setUser(d.user || null)
  wx.setStorageSync(ROLES_KEY, Array.isArray(d.roles) ? d.roles : [])
  wx.setStorageSync(PERMS_KEY, Array.isArray(d.perms) ? d.perms : [])
}

/**
 * 清除全部登录态缓存。
 */
function clearAuth() {
  wx.removeStorageSync(TOKEN_KEY)
  wx.removeStorageSync(USER_KEY)
  wx.removeStorageSync(ROLES_KEY)
  wx.removeStorageSync(PERMS_KEY)
}

/**
 * 判断是否拥有权限码（ADMIN 角色通配）。
 * @param {string} perm 权限码
 * @returns {boolean} 是否拥有权限
 */
function hasPerm(perm) {
  var roles = getRoles()
  if (roles.indexOf('ADMIN') >= 0) return true
  return getPerms().indexOf(perm) >= 0
}

/**
 * 获取或生成设备 ID（用于 mock 模式下稳定映射 openid）。
 * @returns {string} 设备 ID
 */
function getDeviceId() {
  var id = wx.getStorageSync(DEVICE_KEY)
  if (!id) {
    id = 'dev-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10)
    wx.setStorageSync(DEVICE_KEY, id)
  }
  return id
}

module.exports = {
  TOKEN_KEY: TOKEN_KEY,
  getToken: getToken,
  setToken: setToken,
  clearToken: clearToken,
  getUser: getUser,
  setUser: setUser,
  getRoles: getRoles,
  getPerms: getPerms,
  saveAuth: saveAuth,
  clearAuth: clearAuth,
  hasPerm: hasPerm,
  getDeviceId: getDeviceId
}
