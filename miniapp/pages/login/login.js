/**
 * 登录页：
 * 1. onLoad 检查本地 token 是否有效（调 /mini/profile），有效则直接进首页
 * 2. 微信一键登录：wx.login() 取 code → POST /mini/auth/login {code, deviceId}
 *    - 返回 needBind → 展示账号绑定表单 → POST /mini/auth/bind {bindTicket, username, password}
 *    - 已绑定 → 保存登录态并 switchTab 首页
 * 3. 开发模式账号密码登录：POST /mini/auth/dev-login {username, password}
 */
var request = require('../../utils/request')
var auth = require('../../utils/auth')

Page({
  data: {
    checking: true,
    loading: false,
    /** 是否处于绑定账号步骤 */
    needBind: false,
    bindTicket: '',
    /** 绑定表单 */
    bindUsername: '',
    bindPassword: '',
    /** 开发模式登录表单 */
    devMode: false,
    username: '',
    password: ''
  },

  onLoad() {
    this.checkToken()
  },

  /** 检查本地 token 是否有效 */
  checkToken() {
    var token = auth.getToken()
    if (!token) {
      this.setData({ checking: false })
      return
    }
    var that = this
    request
      .get('/mini/profile', {}, { showError: false })
      .then(function (profile) {
        if (profile) {
          that.applyProfile(profile)
          wx.switchTab({ url: '/pages/home/index' })
        } else {
          that.setData({ checking: false })
        }
      })
      .catch(function () {
        auth.clearAuth()
        that.setData({ checking: false })
      })
  },

  /**
   * 用 /mini/profile 返回值刷新本地用户/角色/权限缓存。
   * @param {{user?: Object, roleCodes?: string[], roles?: string[], perms?: string[]}} profile 个人信息
   */
  applyProfile(profile) {
    var d = profile || {}
    auth.setUser(d.user || auth.getUser())
    wx.setStorageSync('lighterp_roles', d.roleCodes || d.roles || [])
    wx.setStorageSync('lighterp_perms', d.perms || [])
  },

  /** 微信一键登录 */
  onWxLogin() {
    if (this.data.loading) return
    this.setData({ loading: true })
    var that = this
    wx.login({
      success: function (res) {
        if (!res.code) {
          that.setData({ loading: false })
          request.toast('微信登录失败：未获取到 code')
          return
        }
        request
          .post('/mini/auth/login', { code: res.code, deviceId: auth.getDeviceId() })
          .then(function (data) {
            that.setData({ loading: false })
            if (data && data.needBind) {
              that.setData({ needBind: true, bindTicket: data.bindTicket || '' })
              return
            }
            that.finishLogin(data)
          })
          .catch(function () {
            that.setData({ loading: false })
          })
      },
      fail: function () {
        that.setData({ loading: false })
        request.toast('微信登录失败')
      }
    })
  },

  /** 绑定账号输入：账号 */
  onBindUsernameInput(e) {
    this.setData({ bindUsername: e.detail.value })
  },

  /** 绑定账号输入：密码 */
  onBindPasswordInput(e) {
    this.setData({ bindPassword: e.detail.value })
  },

  /** 提交账号绑定 */
  onBindSubmit() {
    var u = (this.data.bindUsername || '').trim()
    var p = this.data.bindPassword || ''
    if (!u || !p) {
      request.toast('请输入账号和密码')
      return
    }
    if (this.data.loading) return
    this.setData({ loading: true })
    var that = this
    request
      .post('/mini/auth/bind', { bindTicket: this.data.bindTicket, username: u, password: p })
      .then(function (data) {
        that.setData({ loading: false })
        that.finishLogin(data)
      })
      .catch(function () {
        that.setData({ loading: false })
      })
  },

  /** 返回微信登录 */
  onCancelBind() {
    this.setData({ needBind: false, bindTicket: '', bindUsername: '', bindPassword: '' })
  },

  /** 切换显示开发模式登录 */
  onToggleDevMode() {
    this.setData({ devMode: !this.data.devMode })
  },

  /** 开发模式输入：账号 */
  onUsernameInput(e) {
    this.setData({ username: e.detail.value })
  },

  /** 开发模式输入：密码 */
  onPasswordInput(e) {
    this.setData({ password: e.detail.value })
  },

  /** 提交开发模式账号密码登录 */
  onDevLogin() {
    var u = (this.data.username || '').trim()
    var p = this.data.password || ''
    if (!u || !p) {
      request.toast('请输入账号和密码')
      return
    }
    if (this.data.loading) return
    this.setData({ loading: true })
    var that = this
    request
      .post('/mini/auth/dev-login', { username: u, password: p })
      .then(function (data) {
        that.setData({ loading: false })
        that.finishLogin(data)
      })
      .catch(function () {
        that.setData({ loading: false })
      })
  },

  /**
   * 登录成功：保存 token/user/roles/perms 并进入首页。
   * @param {{token: string, user?: Object, roles?: string[], roleCodes?: string[], perms?: string[]}} data 登录响应
   */
  finishLogin(data) {
    var d = data || {}
    auth.saveAuth({
      token: d.token,
      user: d.user || null,
      roles: d.roles || d.roleCodes || [],
      perms: d.perms || []
    })
    wx.showToast({ title: '登录成功', icon: 'success', duration: 1000 })
    wx.switchTab({ url: '/pages/home/index' })
  }
})
