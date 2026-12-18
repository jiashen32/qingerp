import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'

// 模拟系统管理接口（角色页 + 菜单树）
vi.mock('@/api/system', () => ({
  pageUsers: vi.fn(),
  getUser: vi.fn(),
  createUser: vi.fn(),
  updateUser: vi.fn(),
  deleteUser: vi.fn(),
  resetUserPassword: vi.fn(),
  changeUserStatus: vi.fn(),
  assignUserRoles: vi.fn(),
  listRoles: vi.fn(),
  getRole: vi.fn(),
  createRole: vi.fn(),
  updateRole: vi.fn(),
  deleteRole: vi.fn(),
  getRoleMenus: vi.fn(),
  assignRoleMenus: vi.fn(() => Promise.resolve()),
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
import RolePage from '@/views/system/role/index.vue'
import { useUserStore } from '@/stores/user'
import hasPerm from '@/directives/hasPerm'

const ROLES = [
  { id: 1, roleName: '超级管理员', roleCode: 'ADMIN', sort: 1, status: 1, remark: '' },
  { id: 2, roleName: '采购员', roleCode: 'PURCHASER', sort: 2, status: 1, remark: '采购相关' }
]

const MENU_TREE = [
  {
    id: 1, parentId: 0, name: '系统管理', type: 'M', path: '/system', icon: 'Setting', visible: 1, status: 1,
    children: [
      { id: 10, parentId: 1, name: '用户管理', type: 'C', path: '/system/user', perms: 'system:user:list', children: [] },
      { id: 11, parentId: 1, name: '角色管理', type: 'C', path: '/system/role', perms: 'system:role:list', children: [] }
    ]
  },
  {
    id: 2, parentId: 0, name: '基础资料', type: 'M', path: '/basic', icon: 'Goods', visible: 1, status: 1,
    children: [
      { id: 30, parentId: 2, name: '商品分类', type: 'C', path: '/basic/category', perms: 'basic:category:list', children: [] },
      { id: 31, parentId: 2, name: '商品管理', type: 'C', path: '/basic/product', perms: 'basic:product:list', children: [] }
    ]
  }
]

/** 挂载角色管理页（ADMIN 角色拥有全部权限） */
async function mountPage() {
  const pinia = createPinia()
  setActivePinia(pinia)
  const userStore = useUserStore()
  userStore.roles = ['ADMIN']
  const wrapper = mount(RolePage, { global: { plugins: [pinia, ElementPlus], directives: { hasPerm } } })
  await flushPromises()
  return wrapper
}

describe('views/system/role 菜单权限树', () => {
  beforeEach(() => {
    systemApi.listRoles.mockReset()
    systemApi.listRoles.mockResolvedValue(ROLES)
    systemApi.getMenuTree.mockReset()
    systemApi.getMenuTree.mockResolvedValue(MENU_TREE)
    systemApi.getRoleMenus.mockReset()
    // 采购员仅拥有「基础资料/商品分类」：父节点 2 为半选
    systemApi.getRoleMenus.mockResolvedValue([30])
    systemApi.assignRoleMenus.mockClear()
  })

  it('打开分配权限弹窗后渲染菜单树并按已有权限回显半选状态', async () => {
    const wrapper = await mountPage()
    const permBtn = wrapper.findAll('.perm-btn')[1]
    await permBtn.trigger('click')
    await flushPromises()

    expect(systemApi.getMenuTree).toHaveBeenCalled()
    expect(systemApi.getRoleMenus).toHaveBeenCalledWith(2)

    const tree = wrapper.find('.menu-perm-tree')
    expect(tree.exists()).toBe(true)
    expect(tree.text()).toContain('系统管理')
    expect(tree.text()).toContain('商品分类')
    // 父节点「基础资料」半选、子节点「商品分类」勾选
    expect(tree.findAll('.el-checkbox__input.is-indeterminate').length).toBe(1)
    expect(tree.findAll('.el-checkbox__input.is-checked').length).toBe(1)
  })

  it('保存权限时提交「勾选 + 半选」的全部菜单 id', async () => {
    const wrapper = await mountPage()
    await wrapper.findAll('.perm-btn')[1].trigger('click')
    await flushPromises()

    await wrapper.find('.perm-save-btn').trigger('click')
    await flushPromises()

    expect(systemApi.assignRoleMenus).toHaveBeenCalledWith(2, expect.arrayContaining([2, 30]))
    const ids = systemApi.assignRoleMenus.mock.calls[0][1]
    expect(ids).toHaveLength(2)
  })
})
