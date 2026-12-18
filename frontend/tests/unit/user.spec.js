import { describe, it, expect, beforeEach, vi } from 'vitest'
import { setActivePinia, createPinia } from 'pinia'
import { useUserStore } from '@/stores/user'
import { getToken, setToken, removeToken } from '@/utils/auth'

// mock 认证接口，store 单测不触碰 axios
vi.mock('@/api/auth', () => ({
  login: vi.fn(),
  logout: vi.fn(() => Promise.resolve()),
  getInfo: vi.fn(),
  getCaptcha: vi.fn(() => Promise.resolve({ uuid: 'u1', img: 'data:image/png;base64,xx' })),
  updatePassword: vi.fn(() => Promise.resolve())
}))

import * as authApi from '@/api/auth'

describe('stores/user', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('hasPerm 在 perms 含权限码时为 true，不含时为 false', () => {
    const store = useUserStore()
    store.perms = ['a', 'b:c']
    expect(store.hasPerm('a')).toBe(true)
    expect(store.hasPerm('b:c')).toBe(true)
    expect(store.hasPerm('x')).toBe(false)
  })

  it('hasPerm 在 roles 含 ADMIN 时对任意权限码为 true（通配）', () => {
    const store = useUserStore()
    store.roles = ['ADMIN']
    store.perms = []
    expect(store.hasPerm('system:user:delete')).toBe(true)
  })

  it('hasPerm 支持数组（任一命中）', () => {
    const store = useUserStore()
    store.perms = ['a']
    expect(store.hasPerm(['x', 'a'])).toBe(true)
    expect(store.hasPerm(['x', 'y'])).toBe(false)
  })

  it('setAuth 写入 localStorage 的 lighterp_token 并更新 state', () => {
    const store = useUserStore()
    store.setAuth('tok-123')
    expect(store.token).toBe('tok-123')
    expect(getToken()).toBe('tok-123')
    expect(localStorage.getItem('lighterp_token')).toBe('tok-123')
  })

  it('clearAuth 清空 token、用户信息、角色与权限', () => {
    const store = useUserStore()
    store.setAuth('tok-123')
    store.user = { id: 1, username: 'admin' }
    store.roles = ['ADMIN']
    store.perms = ['a']
    store.menus = [{ id: 1 }]
    store.clearAuth()
    expect(store.token).toBe('')
    expect(store.user).toBeNull()
    expect(store.roles).toEqual([])
    expect(store.perms).toEqual([])
    expect(store.menus).toEqual([])
    expect(getToken()).toBe('')
  })

  it('login 调用接口并保存 token', async () => {
    authApi.login.mockResolvedValue({ token: 'tk-login', expiresIn: 7200 })
    const store = useUserStore()
    await store.login({ username: 'admin', password: 'admin123', captchaUuid: 'u', captchaCode: '1' })
    expect(authApi.login).toHaveBeenCalledTimes(1)
    expect(store.token).toBe('tk-login')
    expect(getToken()).toBe('tk-login')
  })

  it('fetchInfo 填充 user/roles/perms/menus，并标记已加载', async () => {
    authApi.getInfo.mockResolvedValue({
      user: { id: 1, username: 'admin', nickname: '管理员' },
      roles: ['ADMIN'],
      perms: ['report:dashboard:view'],
      menus: [{ id: 9, name: '经营看板', children: [] }]
    })
    const store = useUserStore()
    await store.fetchInfo()
    expect(store.user.username).toBe('admin')
    expect(store.roles).toEqual(['ADMIN'])
    expect(store.perms).toEqual(['report:dashboard:view'])
    expect(store.menus).toHaveLength(1)
    expect(store.infoLoaded).toBe(true)
  })

  it('logout 调用接口并清空本地登录态（接口失败也清空）', async () => {
    authApi.logout.mockRejectedValueOnce(new Error('network'))
    const store = useUserStore()
    store.setAuth('tok')
    await store.logout()
    expect(store.token).toBe('')
    expect(getToken()).toBe('')
  })

  it('hasPerm 在 roles 为空且 perms 为空时返回 false', () => {
    const store = useUserStore()
    expect(store.hasPerm('a')).toBe(false)
  })

  it('setAuth/clearAuth 与 utils/auth 的 localStorage 读写一致', () => {
    setToken('abc')
    expect(getToken()).toBe('abc')
    removeToken()
    expect(getToken()).toBe('')
  })
})
