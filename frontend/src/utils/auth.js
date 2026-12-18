/** 本地存储的 token 键名（约定 §12） */
export const TOKEN_KEY = 'lighterp_token'

/**
 * 读取 token。
 * @returns {string} token，不存在时返回空字符串
 */
export function getToken() {
  try {
    return localStorage.getItem(TOKEN_KEY) || ''
  } catch (e) {
    return ''
  }
}

/**
 * 写入 token。
 * @param {string} token 令牌
 */
export function setToken(token) {
  try {
    localStorage.setItem(TOKEN_KEY, token || '')
  } catch (e) {
    // 存储不可用时静默降级
  }
}

/**
 * 移除 token。
 */
export function removeToken() {
  try {
    localStorage.removeItem(TOKEN_KEY)
  } catch (e) {
    // 存储不可用时静默降级
  }
}
