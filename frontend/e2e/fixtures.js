/**
 * E2E 公共辅助（fixtures）：
 * - test / expect 透传（spec 可 `import { test, expect } from './fixtures'`）
 * - 真实登录：图形验证码由页面从后端获取，答案存于 E2E Redis（DB 14）`lighterp:auth:captcha:{uuid}`，
 *   这里通过 page.on('response') 捕获验证码接口返回的 uuid，再读 Redis 拿真实答案填入表单
 * - 通用交互助手：选择 Element Plus 下拉项、填写数字框、确认 ElMessageBox、等待提示
 * - 请求助手：通过 5173 代理访问后端 API（真实登录拿 token 后造数/核对）
 */
import { test as base, expect, request } from '@playwright/test'
import { getCaptchaCode, deleteByPattern, redisCommand } from './redis.js'
export const test = base
export { expect }

/** 测试账号（与 sql/02_init_data.sql 种子一致） */
export const ACCOUNTS = {
  admin: { username: 'admin', password: 'admin123' },
  purchaser: { username: 'purchaser', password: '123456' },
  sales: { username: 'sales', password: '123456' },
  warehouse: { username: 'warehouse', password: '123456' },
  boss: { username: 'boss', password: '123456' }
}

/** 各角色登录后的落地页（与 stores/user.js landingPath 一致） */
export const LANDING = {
  admin: '/dashboard',
  boss: '/dashboard',
  purchaser: '/purchase/order',
  sales: '/sales/order',
  warehouse: '/inventory/stock'
}

/** 后端 API 基地址（经 Vite 代理，避免跨域） */
export const API_BASE = 'http://localhost:5173'

/**
 * 清理登录 IP 限流与失败计数，避免连续登录触发 429/423。
 * @param {string} [username] 用户名
 */
export async function clearLoginGuards(username) {
  await deleteByPattern('lighterp:ratelimit:login:*')
  if (username) {
    await deleteByPattern(`lighterp:auth:fail:${username}*`)
  }
}

/**
 * 在页面上注册验证码响应监听器（必须在 page.goto 之前调用）。
 * @param {import('@playwright/test').Page} page 页面
 * @returns {() => Promise<{uuid: string, code: string}>} 等待并解析最近一次验证码响应（uuid + Redis 中的真实答案）
 */
export function watchCaptcha(page) {
  let lastBodyPromise = null
  page.on('response', (res) => {
    if (res.url().includes('/api/auth/captcha') && res.status() === 200) {
      lastBodyPromise = res.json().catch(() => null)
    }
  })
  return async () => {
    const deadline = Date.now() + 10_000
    while (!lastBodyPromise && Date.now() < deadline) {
      await new Promise((r) => setTimeout(r, 50))
    }
    const body = lastBodyPromise ? await lastBodyPromise : null
    if (!body || !body.data || !body.data.uuid) {
      throw new Error('未捕获到图形验证码响应')
    }
    const code = await getCaptchaCode(body.data.uuid)
    if (!code) {
      throw new Error(`Redis 中未找到验证码答案：${body.data.uuid}`)
    }
    return { uuid: body.data.uuid, code }
  }
}

/**
 * 等待登录页完成验证码加载（img 已有 data:image src）。
 * @param {import('@playwright/test').Page} page 页面
 */
export async function waitCaptchaRendered(page) {
  await page.waitForFunction(() => {
    const img = document.querySelector('.captcha-img')
    return img && img.getAttribute('src') && img.getAttribute('src').startsWith('data:image')
  })
}

/**
 * 填写登录表单并点击登录（不等待跳转结果，由调用方断言）。
 * @param {import('@playwright/test').Page} page 页面
 * @param {{username: string, password: string, captchaCode: string}} form 表单值
 */
export async function fillLoginForm(page, form) {
  await page.getByPlaceholder('请输入用户名').fill(form.username)
  await page.getByPlaceholder('请输入密码').click()
  await page.getByPlaceholder('请输入密码').fill(form.password)
  await page.getByPlaceholder('请输入验证码').click()
  await page.getByPlaceholder('请输入验证码').fill(form.captchaCode)
  await page.locator('.login-btn').click()
}

/**
 * 真实登录：从 /login 打开页面，读取页面当前验证码的真实答案并提交，等待跳转离开登录页。
 * @param {import('@playwright/test').Page} page 页面
 * @param {{username: string, password: string}} account 账号
 * @param {{redirect?: string}} [opts] 选项（redirect 用于验证登录后回跳地址）
 * @returns {Promise<{uuid: string, code: string}>} 本次使用的验证码
 */
export async function loginAs(page, account, opts = {}) {
  await clearLoginGuards(account.username)
  const waitCaptcha = watchCaptcha(page)
  const loginUrl = opts.redirect ? `/login?redirect=${encodeURIComponent(opts.redirect)}` : '/login'
  await page.goto(loginUrl)
  await page.waitForSelector('.login-page')
  const captcha = await waitCaptcha()
  await waitCaptchaRendered(page)
  await fillLoginForm(page, { username: account.username, password: account.password, captchaCode: captcha.code })
  await page.waitForURL((url) => !url.pathname.startsWith('/login'), { timeout: 15_000 })
  await page.waitForSelector('.layout')
  return captcha
}

/**
 * 通过后端真实登录接口获取带 token 的 APIRequestContext（用于数据准备/后端核对）。
 * @param {{username: string, password: string}} account 账号
 * @returns {Promise<{ctx: import('@playwright/test').APIRequestContext, token: string}>} 请求上下文与 token
 */
export async function apiLogin(account) {
  await clearLoginGuards(account.username)
  const anon = await request.newContext({ baseURL: API_BASE })
  try {
    const cap = await (await anon.get('/api/auth/captcha')).json()
    const code = await getCaptchaCode(cap.data.uuid)
    const res = await anon.post('/api/auth/login', {
      data: {
        username: account.username,
        password: account.password,
        captchaUuid: cap.data.uuid,
        captchaCode: code
      }
    })
    const json = await res.json()
    if (!res.ok() || !json.data || !json.data.token) {
      throw new Error(`API 登录失败：${account.username} → ${res.status()} ${JSON.stringify(json)}`)
    }
    const token = json.data.token
    const ctx = await request.newContext({
      baseURL: API_BASE,
      extraHTTPHeaders: { Authorization: `Bearer ${token}` }
    })
    return { ctx, token }
  } finally {
    await anon.dispose()
  }
}

/**
 * 生成唯一后缀（时间戳 + 随机数），用于 E2E 造数避免冲突。
 * @param {string} [prefix='E2E'] 前缀
 * @returns {string} 唯一字符串
 */
export function uniq(prefix = 'E2E') {
  return `${prefix}${Date.now().toString(36)}${Math.floor(Math.random() * 1000)}`
}

/**
 * 点击 el-select 并等待下拉框可见；页面路由过渡（out-in）期间点击可能丢失，失败时重试。
 * @param {import('@playwright/test').Page} page 页面
 * @param {import('@playwright/test').Locator} el el-select 元素
 * @returns {Promise<import('@playwright/test').Locator>} 可见的下拉面板定位器
 */
async function openSelectDropdown(page, el) {
  const dropdown = page.locator('.el-select-dropdown:visible').last()
  for (let attempt = 0; attempt < 4; attempt++) {
    await el.click()
    try {
      await dropdown.waitFor({ state: 'visible', timeout: 1500 })
      return dropdown
    } catch (e) {
      // 过渡期间点击未生效，等待后重试
      await page.waitForTimeout(300)
    }
  }
  await dropdown.waitFor({ state: 'visible', timeout: 5000 })
  return dropdown
}

/**
 * 在 Element Plus 的 el-select 中选择第一项或按文本包含匹配的项（非远程搜索）。
 * @param {import('@playwright/test').Page} page 页面
 * @param {string|import('@playwright/test').Locator} selector 选择器或定位器
 * @param {string} [optionText] 选项文本（包含匹配）；省略时取第一项
 */
export async function pickSelect(page, selector, optionText) {
  const el = typeof selector === 'string' ? page.locator(selector).first() : selector.first()
  const dropdown = await openSelectDropdown(page, el)
  if (optionText) {
    const target = dropdown.locator('.el-select-dropdown__item', { hasText: optionText }).first()
    await target.waitFor({ state: 'visible', timeout: 8000 })
    await target.click()
  } else {
    const first = dropdown.locator('.el-select-dropdown__item').first()
    await expect(first).toBeVisible({ timeout: 8000 })
    await first.click()
  }
  await page.waitForTimeout(200)
}

/**
 * 选择一个远程搜索 el-select 项：先输入关键字触发远程搜索，再点选指定文本。
 * @param {import('@playwright/test').Page} page 页面
 * @param {string|import('@playwright/test').Locator} selector 选择器或定位器
 * @param {string} keyword 搜索关键字
 * @param {string} [optionText] 选项文本（默认与 keyword 相同）
 */
export async function searchSelect(page, selector, keyword, optionText) {
  const el = typeof selector === 'string' ? page.locator(selector).first() : selector.first()
  const dropdown = await openSelectDropdown(page, el)
  const input = el.locator('input').first()
  if (await input.count()) {
    await input.fill(keyword)
  } else {
    await page.keyboard.type(keyword)
  }
  const target = dropdown.locator('.el-select-dropdown__item', { hasText: optionText || keyword }).first()
  await target.waitFor({ state: 'visible', timeout: 8000 })
  await target.click()
  await page.waitForTimeout(200)
}

/**
 * 填写 el-input-number 的值并失焦（确保 change 事件触发、v-model 同步）。
 * @param {import('@playwright/test').Locator} locator 输入框外层或 input
 * @param {string|number} value 值
 */
export async function fillNumber(locator, value) {
  const input = locator.locator('input').first()
  const target = (await input.count()) > 0 ? input : locator
  await target.click()
  await target.fill(String(value))
  await target.blur()
}

/**
 * 点击 ElMessageBox 的确认按钮。
 * @param {import('@playwright/test').Page} page 页面
 * @param {string} [buttonText='确定'] 按钮文本
 */
export async function confirmBox(page, buttonText = '确定') {
  const box = page.locator('.el-message-box')
  await box.waitFor({ state: 'visible', timeout: 8000 })
  await box.locator('.el-message-box__btns button', { hasText: buttonText }).click()
  await box.waitFor({ state: 'hidden', timeout: 8000 }).catch(() => {})
}

/**
 * 断言出现一条 ElMessage 提示。
 * @param {import('@playwright/test').Page} page 页面
 * @param {RegExp|string} text 消息文本
 */
export async function expectMessage(page, text) {
  const msg = page.locator('.el-message', { hasText: text }).last()
  await expect(msg).toBeVisible({ timeout: 8000 })
}

/**
 * 打开顶部用户下拉并执行命令（profile / logout）。
 * @param {import('@playwright/test').Page} page 页面
 * @param {'profile'|'logout'} command 命令
 * @param {{confirm?: boolean}} [opts] logout 是否确认
 */
export async function userMenu(page, command, opts = {}) {
  await page.locator('.user-dropdown').click()
  const item = page
    .locator('.el-dropdown-menu__item', { hasText: command === 'logout' ? '退出登录' : '个人中心' })
    .last()
  await item.waitFor({ state: 'visible', timeout: 5000 })
  await item.click()
  if (command === 'logout' && opts.confirm !== false) {
    await confirmBox(page, '确定')
    await page.waitForURL((url) => url.pathname.startsWith('/login'), { timeout: 10_000 })
  }
}

/**
 * 定位容器内由 label 文本标识的表单项（Element Plus el-form-item）。
 * @param {import('@playwright/test').Page|import('@playwright/test').Locator} scope 容器（页面或弹窗/表单）
 * @param {string} label 标签文本（包含匹配，尽量传完整标签）
 * @returns {import('@playwright/test').Locator} 表单项定位器
 */
export function field(scope, label) {
  return scope
    .locator('.el-form-item')
    .filter({ has: scope.locator('.el-form-item__label', { hasText: label }) })
    .first()
}

/**
 * 等待页面内的 loading 遮罩全部消失（el-loading）。
 * @param {import('@playwright/test').Page} page 页面
 */
export async function waitIdle(page) {
  await page.waitForFunction(
    () => document.querySelectorAll('.el-loading-mask').length === 0,
    null,
    { timeout: 15_000 }
  )
}

/**
 * 通过 API 查询某仓库某商品编码（skuNo）的库存数量。
 * @param {import('@playwright/test').APIRequestContext} ctx 已认证的请求上下文
 * @param {number} warehouseId 仓库 ID
 * @param {string} skuNo 商品编码
 * @returns {Promise<number>} 库存数量（无库存行返回 0）
 */
export async function stockOf(ctx, warehouseId, skuNo) {
  const res = await ctx.get('/api/inventory/stocks', {
    params: { warehouseId, keyword: skuNo, pageSize: 50 }
  })
  const json = await res.json()
  const row = (json.data?.list || []).find((r) => r.skuNo === skuNo)
  return row ? Number(row.quantity) : 0
}

/** 清理 E2E 测试可能产生的防重复提交 key */
export async function clearRepeatKeys() {
  await deleteByPattern('lighterp:repeat:*')
}

export { redisCommand }
