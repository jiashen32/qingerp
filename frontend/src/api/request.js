import axios from 'axios'
import { ElMessage } from 'element-plus'
import { getToken, removeToken } from '@/utils/auth'

/**
 * 统一 axios 实例（约定 §12）：
 * - baseURL `/api`
 * - 请求头注入 `Authorization: Bearer <token>`
 * - 2xx 且业务 code===200 时 resolve `data`；Blob 响应直接 resolve
 * - 401 清 token 并跳 `/login`；403 提示「没有权限执行此操作」；其他错误 ElMessage.error(msg)
 */
const service = axios.create({
  baseURL: '/api',
  timeout: 30000
})

/** 避免 401 并发时重复跳转 */
let redirecting = false

/**
 * 跳转到登录页（整页跳转，避免与 router 循环依赖）。
 */
function redirectToLogin() {
  if (redirecting) return
  redirecting = true
  removeToken()
  const path = window.location.pathname + window.location.search
  const target = path && path !== '/login' ? `/login?redirect=${encodeURIComponent(path)}` : '/login'
  window.location.href = target
  setTimeout(() => {
    redirecting = false
  }, 1000)
}

// 请求拦截器：注入 token
service.interceptors.request.use(
  (config) => {
    const token = getToken()
    if (token) {
      config.headers = config.headers || {}
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

// 响应拦截器：统一解包与错误提示
service.interceptors.response.use(
  (response) => {
    // Blob / 文件流响应直接放行
    if (response.config && response.config.responseType === 'blob') {
      return response
    }
    if (response.data instanceof Blob) {
      return response
    }
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 200) {
        return body.data
      }
      ElMessage.error(body.msg || '请求失败')
      return Promise.reject(new Error(body.msg || '请求失败'))
    }
    return body
  },
  (error) => {
    const response = error.response
    const status = response ? response.status : 0
    const body = response ? response.data : null
    let msg = (body && typeof body === 'object' && body.msg) || error.message || '网络异常，请稍后重试'
    if (status === 401) {
      msg = (body && body.msg) || '登录已过期，请重新登录'
      ElMessage.error(msg)
      redirectToLogin()
    } else if (status === 403) {
      msg = '没有权限执行此操作'
      ElMessage.error(msg)
    } else if (status === 400 || status === 404 || status === 409 || status === 423 || status === 429) {
      ElMessage.error(msg)
    } else if (status >= 500 || status === 0) {
      ElMessage.error(msg || '服务异常，请稍后重试')
    } else {
      ElMessage.error(msg)
    }
    const wrapped = new Error(msg)
    wrapped.code = status
    wrapped.status = status
    wrapped.response = response
    return Promise.reject(wrapped)
  }
)

export default service
