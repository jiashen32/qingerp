import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus, { ElMessage } from 'element-plus'

const pushMock = vi.fn()
const replaceMock = vi.fn()

vi.mock('vue-router', async (importOriginal) => {
  const actual = await importOriginal()
  return {
    ...actual,
    useRouter: () => ({ push: pushMock, replace: replaceMock }),
    useRoute: () => ({ query: {} })
  }
})

vi.mock('@/api/auth', () => ({
  getCaptcha: vi.fn(() => Promise.resolve({ uuid: 'uuid-1', img: 'data:image/png;base64,AAAA' })),
  login: vi.fn(),
  logout: vi.fn(() => Promise.resolve()),
  getInfo: vi.fn(() => Promise.resolve({
    user: { id: 1, username: 'admin', nickname: '系统管理员' },
    roles: ['ADMIN'],
    perms: ['report:dashboard:view'],
    menus: []
  })),
  updatePassword: vi.fn(() => Promise.resolve())
}))

vi.mock('element-plus', async (importOriginal) => {
  const actual = await importOriginal()
  return {
    ...actual,
    ElMessage: { success: vi.fn(), error: vi.fn(), warning: vi.fn(), info: vi.fn() }
  }
})

import * as authApi from '@/api/auth'
import LoginPage from '@/views/login/index.vue'
import { getToken } from '@/utils/auth'

/** 挂载登录页并等待验证码加载完成 */
async function mountLogin() {
  const wrapper = mount(LoginPage, {
    global: { plugins: [createPinia(), ElementPlus] }
  })
  await flushPromises()
  return wrapper
}

describe('views/login', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    pushMock.mockClear()
    replaceMock.mockClear()
    authApi.login.mockReset()
    ElMessage.error.mockClear()
  })

  it('挂载后拉取验证码图片并展示开发账号提示', async () => {
    const wrapper = await mountLogin()
    expect(authApi.getCaptcha).toHaveBeenCalled()
    expect(wrapper.find('img.captcha-img').attributes('src')).toContain('data:image/png;base64')
    expect(wrapper.text()).toContain('admin')
  })

  it('表单必填校验：未填写时提交不调用登录接口', async () => {
    const wrapper = await mountLogin()
    await wrapper.find('button.login-btn').trigger('click')
    await flushPromises()
    // el-form-item 的错误提示经 100ms 防抖后渲染
    await new Promise((resolve) => setTimeout(resolve, 200))
    await flushPromises()
    expect(authApi.login).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('请输入用户名')
    expect(wrapper.text()).toContain('请输入密码')
  })

  it('提交成功：调用 login 并保存 token，然后按角色跳转落地页', async () => {
    authApi.login.mockResolvedValue({ token: 'tk-ok', expiresIn: 7200 })
    const wrapper = await mountLogin()

    await wrapper.find('input[type="text"]').setValue('admin')
    await wrapper.find('input[type="password"]').setValue('admin123')
    await wrapper.find('input[placeholder="请输入验证码"]').setValue('1234')
    await wrapper.find('button.login-btn').trigger('click')
    await flushPromises()

    expect(authApi.login).toHaveBeenCalledWith({
      username: 'admin',
      password: 'admin123',
      captchaUuid: 'uuid-1',
      captchaCode: '1234'
    })
    expect(getToken()).toBe('tk-ok')
    expect(pushMock).toHaveBeenCalledWith('/dashboard')
  })

  it('登录失败：显示错误消息并刷新验证码', async () => {
    authApi.login.mockRejectedValue(new Error('用户名或密码错误'))
    const wrapper = await mountLogin()
    authApi.getCaptcha.mockClear()

    await wrapper.find('input[type="text"]').setValue('admin')
    await wrapper.find('input[type="password"]').setValue('bad')
    await wrapper.find('input[placeholder="请输入验证码"]').setValue('0000')
    await wrapper.find('button.login-btn').trigger('click')
    await flushPromises()

    expect(ElMessage.error).toHaveBeenCalledWith('用户名或密码错误')
    expect(getToken()).toBe('')
    expect(pushMock).not.toHaveBeenCalled()
    expect(authApi.getCaptcha).toHaveBeenCalled()
  })
})
