import request from './request'

/**
 * 获取图形验证码。
 * @returns {Promise<{uuid: string, img: string}>} 验证码 uuid 与 base64 图片
 */
export function getCaptcha() {
  return request.get('/auth/captcha')
}

/**
 * 账号密码登录。
 * @param {{username: string, password: string, captchaUuid: string, captchaCode: string}} data 登录参数
 * @returns {Promise<{token: string, expiresIn: number}>} 令牌信息
 */
export function login(data) {
  return request.post('/auth/login', data)
}

/**
 * 退出登录。
 * @returns {Promise<void>}
 */
export function logout() {
  return request.post('/auth/logout')
}

/**
 * 获取当前登录用户信息（用户、角色、权限、菜单）。
 * @returns {Promise<{user: Object, roles: string[], perms: string[], menus: Array}>}
 */
export function getInfo() {
  return request.get('/auth/info')
}

/**
 * 修改当前用户密码。
 * @param {{oldPassword: string, newPassword: string}} data 改密参数
 * @returns {Promise<void>}
 */
export function updatePassword(data) {
  return request.put('/auth/password', data)
}
