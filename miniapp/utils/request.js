/**
 * wx.request 封装：
 * - baseURL 常量 `http://localhost:8080/api`
 * - 自动携带 Authorization: Bearer <token>
 * - 业务 code === 200 时 resolve data；401 清 token 并 reLaunch 登录页；其他错误 showToast 并 reject
 */

var auth = require('./auth')

var BASE_URL = 'http://localhost:8080/api'

/** 401 并发跳转去重标记 */
var redirecting = false

/**
 * 跳转登录页（清空本地登录态）。
 */
function gotoLogin() {
  auth.clearAuth()
  if (redirecting) return
  redirecting = true
  wx.reLaunch({
    url: '/pages/login/login',
    complete: function () {
      setTimeout(function () {
        redirecting = false
      }, 500)
    }
  })
}

/**
 * 显示错误提示（不阻塞）。
 * @param {string} msg 提示内容
 */
function toast(msg) {
  wx.showToast({ title: msg || '请求失败', icon: 'none', duration: 2000 })
}

/**
 * 发起请求。
 * @param {{url: string, method?: string, data?: Object, showError?: boolean}} options 请求参数
 *   - url：相对路径（如 `/mini/home`）
 *   - method：GET/POST/PUT/DELETE，默认 GET
 *   - data：GET 时拼为 query；其他作为 JSON body
 *   - showError：错误时是否 toast，默认 true
 * @returns {Promise<*>} 业务数据（code===200 的 data）
 */
function request(options) {
  var opts = options || {}
  var method = (opts.method || 'GET').toUpperCase()
  var header = { 'Content-Type': 'application/json' }
  var token = auth.getToken()
  if (token) header.Authorization = 'Bearer ' + token
  return new Promise(function (resolve, reject) {
    wx.request({
      url: BASE_URL + opts.url,
      method: method,
      data: opts.data || {},
      header: header,
      timeout: 30000,
      success: function (res) {
        var status = res.statusCode
        var body = res.data || {}
        if (status === 401) {
          toast('登录已过期，请重新登录')
          gotoLogin()
          reject(new Error('未登录或登录已过期'))
          return
        }
        if (status >= 200 && status < 300 && body && body.code === 200) {
          resolve(body.data)
          return
        }
        var msg = (body && body.msg) || ('请求失败（' + status + '）')
        if (opts.showError !== false) toast(msg)
        var err = new Error(msg)
        err.status = status
        err.code = body && body.code
        reject(err)
      },
      fail: function (err) {
        var msg = '网络异常，请检查后端服务是否启动'
        if (opts.showError !== false) toast(msg)
        var e = new Error(msg)
        e.status = 0
        e.raw = err
        reject(e)
      }
    })
  })
}

/**
 * GET 请求辅助。
 * @param {string} url 相对路径
 * @param {Object} [data] 查询参数
 * @param {Object} [extra] 其他选项
 * @returns {Promise<*>} 业务数据
 */
function get(url, data, extra) {
  var o = { url: url, method: 'GET', data: data || {} }
  if (extra) for (var k in extra) o[k] = extra[k]
  return request(o)
}

/**
 * POST 请求辅助。
 * @param {string} url 相对路径
 * @param {Object} [data] 请求体
 * @param {Object} [extra] 其他选项
 * @returns {Promise<*>} 业务数据
 */
function post(url, data, extra) {
  var o = { url: url, method: 'POST', data: data || {} }
  if (extra) for (var k in extra) o[k] = extra[k]
  return request(o)
}

/**
 * PUT 请求辅助。
 * @param {string} url 相对路径
 * @param {Object} [data] 请求体
 * @param {Object} [extra] 其他选项
 * @returns {Promise<*>} 业务数据
 */
function put(url, data, extra) {
  var o = { url: url, method: 'PUT', data: data || {} }
  if (extra) for (var k in extra) o[k] = extra[k]
  return request(o)
}

/**
 * DELETE 请求辅助。
 * @param {string} url 相对路径
 * @param {Object} [data] 请求体
 * @param {Object} [extra] 其他选项
 * @returns {Promise<*>} 业务数据
 */
function del(url, data, extra) {
  var o = { url: url, method: 'DELETE', data: data || {} }
  if (extra) for (var k in extra) o[k] = extra[k]
  return request(o)
}

module.exports = {
  BASE_URL: BASE_URL,
  request: request,
  get: get,
  post: post,
  put: put,
  del: del,
  toast: toast
}
