/**
 * 01 认证 E2E：
 * - 未登录访问受保护路由 → 跳转 /login?redirect=...
 * - 错误验证码 → 提示「验证码错误」，刷新验证码（新 uuid）
 * - 正确验证码 + 错误密码 → 提示「用户名或密码错误」，刷新验证码
 * - 正确账号密码 → 跳转落地页 /dashboard，展示布局与用户信息
 * - 退出登录 → 回 /login，再次访问受保护路由被拦截
 */
import { test, expect, ACCOUNTS, LANDING, loginAs, fillLoginForm, waitCaptchaRendered, userMenu, clearLoginGuards } from './fixtures.js'

test.describe('认证与登录', () => {
  test('未登录访问受保护路由跳转登录页并携带 redirect', async ({ page }) => {
    await page.goto('/purchase/order')
    await page.waitForURL(/\/login/)
    expect(new URL(page.url()).searchParams.get('redirect')).toBe('/purchase/order')
    await expect(page.locator('.login-page')).toBeVisible()
    await expect(page.locator('.captcha-img')).toHaveAttribute('src', /^data:image\/png;base64,/)
  })

  test('验证码错误提示并自动刷新验证码', async ({ page }) => {
    await clearLoginGuards()
    const uuids = []
    page.on('response', async (res) => {
      if (res.url().includes('/api/auth/captcha') && res.status() === 200) {
        const body = await res.json().catch(() => null)
        if (body?.data?.uuid) uuids.push(body.data.uuid)
      }
    })
    await page.goto('/login')
    await page.waitForSelector('.login-page')
    await expect.poll(() => uuids.length, { timeout: 10_000 }).toBe(1)
    await waitCaptchaRendered(page)

    await fillLoginForm(page, {
      username: ACCOUNTS.admin.username,
      password: ACCOUNTS.admin.password,
      captchaCode: 'zzzz' // 4 位验证码，必然不匹配
    })
    await expect(page.locator('.el-message', { hasText: '验证码错误' }).last()).toBeVisible({ timeout: 8000 })
    // 失败后刷新验证码：产生新的 uuid
    await expect.poll(() => uuids.length, { timeout: 10_000 }).toBe(2)
    expect(uuids[0]).not.toBe(uuids[1])
    await expect(page.locator('.login-page')).toBeVisible()
  })

  test('点击验证码图片刷新验证码', async ({ page }) => {
    const uuids = []
    page.on('response', async (res) => {
      if (res.url().includes('/api/auth/captcha') && res.status() === 200) {
        const body = await res.json().catch(() => null)
        if (body?.data?.uuid) uuids.push(body.data.uuid)
      }
    })
    await page.goto('/login')
    await expect.poll(() => uuids.length, { timeout: 10_000 }).toBe(1)
    await waitCaptchaRendered(page)
    const firstUuid = uuids[0]
    await page.locator('.captcha-img').click()
    await expect.poll(() => uuids.length, { timeout: 10_000 }).toBe(2)
    expect(uuids[1]).not.toBe(firstUuid)
  })

  test('密码错误提示并停留在登录页', async ({ page }) => {
    await clearLoginGuards(ACCOUNTS.admin.username)
    const waitCaptcha = (() => {
      let p = null
      page.on('response', async (res) => {
        if (res.url().includes('/api/auth/captcha') && res.status() === 200) p = await res.json()
      })
      return async () => {
        await expect.poll(() => !!p, { timeout: 10_000 }).toBe(true)
        const body = await p
        const { getCaptchaCode } = await import('./redis.js')
        return { uuid: body.data.uuid, code: await getCaptchaCode(body.data.uuid) }
      }
    })()
    await page.goto('/login')
    await page.waitForSelector('.login-page')
    const cap = await waitCaptcha()
    await waitCaptchaRendered(page)
    await fillLoginForm(page, {
      username: ACCOUNTS.admin.username,
      password: 'wrong-password',
      captchaCode: cap.code
    })
    await expect(page.locator('.el-message', { hasText: '用户名或密码错误' }).last()).toBeVisible({ timeout: 8000 })
    await expect(page.locator('.login-page')).toBeVisible()
    expect(new URL(page.url()).pathname).toBe('/login')
  })

  test('管理员真实登录成功进入看板并展示用户信息', async ({ page }) => {
    await loginAs(page, ACCOUNTS.admin)
    expect(new URL(page.url()).pathname).toBe(LANDING.admin)
    await expect(page.locator('.layout')).toBeVisible()
    await expect(page.locator('.sidebar-menu')).toContainText('系统管理')
    await expect(page.locator('.sidebar-menu')).toContainText('库存管理')
    await expect(page.locator('.user-name')).toContainText('系统管理员')
    await expect(page.locator('.dashboard-page .stat-card')).toHaveCount(9)
  })

  test('登录后回跳 redirect 指定页面', async ({ page }) => {
    await loginAs(page, ACCOUNTS.admin, { redirect: '/basic/product' })
    await page.waitForURL(/\/basic\/product/)
    await expect(page.locator('.page-card-title').first()).toContainText('商品管理')
  })

  test('退出登录后保护路由跳回登录页', async ({ page }) => {
    await loginAs(page, ACCOUNTS.admin)
    await userMenu(page, 'logout')
    expect(new URL(page.url()).pathname).toBe('/login')
    // 本地 token 已清除
    expect(await page.evaluate(() => localStorage.getItem('lighterp_token'))).toBeFalsy()
    await page.goto('/dashboard')
    await page.waitForURL(/\/login/)
    expect(new URL(page.url()).searchParams.get('redirect')).toBe('/dashboard')
  })
})
