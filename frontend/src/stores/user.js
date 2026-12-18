import { defineStore } from 'pinia'
import { getToken, setToken, removeToken } from '@/utils/auth'
import * as authApi from '@/api/auth'

/**
 * 根据角色计算登录后的落地页（设计 §4.4）。
 * ADMIN/BOSS → /dashboard；PURCHASER → /purchase/order；SALES → /sales/order；WAREHOUSE → /inventory/stock。
 * 多角色按「最宽权限」判断（含 ADMIN/BOSS 进 /dashboard）。
 * @param {string[]} roles 角色编码列表
 * @returns {string} 落地页路由
 */
export function landingPath(roles) {
  const list = Array.isArray(roles) ? roles : []
  if (list.includes('ADMIN') || list.includes('BOSS')) return '/dashboard'
  if (list.includes('PURCHASER')) return '/purchase/order'
  if (list.includes('SALES')) return '/sales/order'
  if (list.includes('WAREHOUSE')) return '/inventory/stock'
  if (list.includes('ADMIN') || list.length === 0) return '/dashboard'
  return '/dashboard'
}

/**
 * 用户登录态 store：token、用户信息、角色、权限、菜单。
 */
export const useUserStore = defineStore('user', {
  state: () => ({
    token: getToken(),
    user: null,
    roles: [],
    perms: [],
    menus: [],
    infoLoaded: false
  }),
  getters: {
    /** 显示名：优先昵称，其次用户名 */
    displayName: (state) => (state.user ? state.user.nickname || state.user.username : ''),
    /** 是否超级管理员 */
    isAdmin: (state) => state.roles.includes('ADMIN')
  },
  actions: {
    /**
     * 判断当前用户是否拥有指定权限码。
     * ADMIN 角色通配；支持单个权限码或权限码数组（任一命中）。
     * @param {string|string[]} perm 权限码
     * @returns {boolean} 是否拥有权限
     */
    hasPerm(perm) {
      if (this.roles.includes('ADMIN')) return true
      const need = Array.isArray(perm) ? perm : [perm]
      return need.some((p) => this.perms.includes(p))
    },

    /**
     * 判断当前用户是否拥有任一指定角色。
     * @param {string|string[]} role 角色编码
     * @returns {boolean} 是否拥有角色
     */
    hasRole(role) {
      const need = Array.isArray(role) ? role : [role]
      return need.some((r) => this.roles.includes(r))
    },

    /**
     * 设置登录令牌并写入 localStorage。
     * @param {string} token 令牌
     */
    setAuth(token) {
      this.token = token || ''
      setToken(this.token)
    },

    /**
     * 调用登录接口并保存 token。
     * @param {{username: string, password: string, captchaUuid: string, captchaCode: string}} data 登录参数
     * @returns {Promise<{token: string, expiresIn: number}>} 令牌信息
     */
    async login(data) {
      const res = await authApi.login(data)
      this.setAuth(res && res.token)
      return res
    },

    /**
     * 拉取当前登录用户信息（角色、权限、菜单）。
     * @returns {Promise<Object>} 用户信息
     */
    async fetchInfo() {
      const data = await authApi.getInfo()
      this.user = data.user || null
      this.roles = data.roles || []
      this.perms = data.perms || []
      this.menus = data.menus || []
      this.infoLoaded = true
      return data
    },

    /**
     * 清空本地登录态（token、用户、角色、权限、菜单）。
     */
    clearAuth() {
      this.token = ''
      this.user = null
      this.roles = []
      this.perms = []
      this.menus = []
      this.infoLoaded = false
      removeToken()
    },

    /**
     * 退出登录：调用接口后清空本地登录态（接口失败也清空）。
     * @returns {Promise<void>}
     */
    async logout() {
      try {
        await authApi.logout()
      } catch (e) {
        // 忽略登出接口错误，确保本地状态被清理
      } finally {
        this.clearAuth()
      }
    },

    /**
     * 重置状态（不调用接口，用于登录失效/测试）。
     */
    reset() {
      this.clearAuth()
    },

    /**
     * 获取当前角色对应的落地页。
     * @returns {string} 落地页路径
     */
    landingPath() {
      return landingPath(this.roles)
    }
  }
})
