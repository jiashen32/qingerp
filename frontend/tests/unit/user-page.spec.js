import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'

// 模拟系统管理接口
vi.mock('@/api/system', () => ({
  pageUsers: vi.fn(),
  getUser: vi.fn(),
  createUser: vi.fn(() => Promise.resolve(1)),
  updateUser: vi.fn(() => Promise.resolve()),
  deleteUser: vi.fn(() => Promise.resolve()),
  resetUserPassword: vi.fn(() => Promise.resolve()),
  changeUserStatus: vi.fn(() => Promise.resolve()),
  assignUserRoles: vi.fn(() => Promise.resolve()),
  listRoles: vi.fn(() => Promise.resolve([
    { id: 1, roleName: '超级管理员', roleCode: 'ADMIN' },
    { id: 2, roleName: '采购员', roleCode: 'PURCHASER' }
  ])),
  getRole: vi.fn(),
  createRole: vi.fn(),
  updateRole: vi.fn(),
  deleteRole: vi.fn(),
  getRoleMenus: vi.fn(),
  assignRoleMenus: vi.fn(),
  getMenuTree: vi.fn(),
  getMenu: vi.fn(),
  createMenu: vi.fn(),
  updateMenu: vi.fn(),
  deleteMenu: vi.fn(),
  pageOperLogs: vi.fn(),
  clearOperLogs: vi.fn(),
  pageLoginLogs: vi.fn()
}))

vi.mock('element-plus', async (importOriginal) => {
  const actual = await importOriginal()
  return {
    ...actual,
    ElMessageBox: {
      ...actual.ElMessageBox,
      confirm: vi.fn(() => Promise.resolve('confirm'))
    },
    ElMessage: { success: vi.fn(), error: vi.fn(), warning: vi.fn(), info: vi.fn() }
  }
})

import * as systemApi from '@/api/system'
import UserPage from '@/views/system/user/index.vue'
import { useUserStore } from '@/stores/user'
import hasPerm from '@/directives/hasPerm'

const USERS = [
  {
    id: 1, username: 'admin', nickname: '系统管理员', phone: '13800000001', email: 'admin@lighterp.local',
    status: 1, roleIds: [1], roleCodes: ['ADMIN'], roleNames: ['超级管理员'], createTime: '2026-11-19 08:00:00'
  },
  {
    id: 2, username: 'purchaser', nickname: '采购员小张', phone: '13800000002', email: '',
    status: 1, roleIds: [2], roleCodes: ['PURCHASER'], roleNames: ['采购员'], createTime: '2026-11-19 08:00:00'
  }
]

/** 挂载用户管理页（ADMIN 角色拥有全部权限） */
async function mountPage() {
  const pinia = createPinia()
  setActivePinia(pinia)
  const userStore = useUserStore()
  userStore.roles = ['ADMIN']
  const wrapper = mount(UserPage, { global: { plugins: [pinia, ElementPlus], directives: { hasPerm } } })
  await flushPromises()
  return wrapper
}

describe('views/system/user', () => {
  beforeEach(() => {
    systemApi.pageUsers.mockReset()
    systemApi.pageUsers.mockResolvedValue({ list: USERS, total: 25, pageNum: 1, pageSize: 10 })
    systemApi.changeUserStatus.mockClear()
    systemApi.listRoles.mockClear()
  })

  it('挂载后加载用户分页并渲染用户名、昵称与角色名', async () => {
    const wrapper = await mountPage()
    expect(systemApi.pageUsers).toHaveBeenCalled()
    expect(wrapper.text()).toContain('admin')
    expect(wrapper.text()).toContain('系统管理员')
    expect(wrapper.text()).toContain('采购员小张')
    expect(wrapper.text()).toContain('采购员')
  })

  it('分页渲染：点击第 2 页带 pageNum=2 重新请求', async () => {
    const wrapper = await mountPage()
    systemApi.pageUsers.mockClear()
    const pages = wrapper.findAll('.el-pager li')
    expect(pages.length).toBe(3)
    await pages[1].trigger('click')
    await flushPromises()
    expect(systemApi.pageUsers).toHaveBeenCalledWith(expect.objectContaining({ pageNum: 2 }))
  })

  it('状态开关：切换时调用 changeUserStatus', async () => {
    const wrapper = await mountPage()
    const switches = wrapper.findAll('.status-switch .el-switch')
    expect(switches.length).toBeGreaterThan(1)
    // 第 1 行 admin 为内置管理员禁用启停，切换第 2 行（purchaser）
    await switches[1].trigger('click')
    await flushPromises()
    expect(systemApi.changeUserStatus).toHaveBeenCalledWith(2, 0)
  })
})
