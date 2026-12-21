/**
 * 个人中心页（tabBar 页面）：
 * - 展示昵称、账号、角色
 * - 修改密码：弹层表单 → PUT /mini/auth/password {oldPassword, newPassword}
 * - 解绑微信：确认 → POST /mini/auth/unbind
 * - 退出登录：确认 → POST /mini/auth/logout → 清缓存 → 登录页
 */
var request = require('../../utils/request')
var auth = require('../../utils/auth')
var logic = require('../../utils/logic')

/**
 * 计算头像展示字符：优先昵称首字符，其次账号首字符，兜底「用」。
 * （WXML 不支持 `(expr)[0]` 写法，需在 JS 中预先计算）
 * @param {{nickname?: string, username?: string}|null} user 用户信息
 * @returns {string} 单字符头像文本
 */
function avatarChar(user) {
  var u = user || {}
  var name = u.nickname || u.username || '用'
  return String(name).charAt(0) || '用'
}

Page({
  data: {
    user: null,
    avatarText: '用',
    roleText: '',
    showPwd: false,
    oldPassword: '',
    newPassword: '',
    confirmPassword: '',
    saving: false,
    unbinding: false
  },

  onShow() {
    if (!auth.getToken()) {
      wx.reLaunch({ url: '/pages/login/login' })
      return
    }
    this.loadProfile()
  },

  /** 加载个人信息 */
  loadProfile() {
    var that = this
    return request
      .get('/mini/profile', {}, { showError: false })
      .then(function (profile) {
        var d = profile || {}
        var roles = d.roleCodes || d.roles || []
        var u = d.user || null
        auth.setUser(u)
        wx.setStorageSync('lighterp_roles', roles)
        wx.setStorageSync('lighterp_perms', d.perms || [])
        that.setData({
          user: u,
          avatarText: avatarChar(u),
          roleText: roles.map(function (r) {
            return logic.roleLabel(r)
          }).join(' / ')
        })
      })
      .catch(function () {
        var u = auth.getUser()
        that.setData({ user: u, avatarText: avatarChar(u) })
      })
  },

  /** 打开修改密码表单 */
  openPwd() {
    this.setData({ showPwd: true, oldPassword: '', newPassword: '', confirmPassword: '' })
  },

  /** 关闭修改密码表单 */
  closePwd() {
    this.setData({ showPwd: false })
  },

  /** 弹层内容区占位点击（阻止冒泡到遮罩关闭弹层） */
  noop() {},

  /** 原密码输入 */
  onOldPwdInput(e) {
    this.setData({ oldPassword: e.detail.value })
  },

  /** 新密码输入 */
  onNewPwdInput(e) {
    this.setData({ newPassword: e.detail.value })
  },

  /** 确认密码输入 */
  onConfirmPwdInput(e) {
    this.setData({ confirmPassword: e.detail.value })
  },

  /** 提交修改密码 */
  onSubmitPwd() {
    var oldPwd = this.data.oldPassword
    var newPwd = this.data.newPassword
    if (!oldPwd || !newPwd) {
      request.toast('请填写原密码和新密码')
      return
    }
    if (newPwd.length < 6) {
      request.toast('新密码长度不能小于 6 位')
      return
    }
    if (newPwd !== this.data.confirmPassword) {
      request.toast('两次输入的新密码不一致')
      return
    }
    if (this.data.saving) return
    this.setData({ saving: true })
    var that = this
    request
      .put('/mini/auth/password', { oldPassword: oldPwd, newPassword: newPwd })
      .then(function () {
        that.setData({ saving: false, showPwd: false })
        wx.showToast({ title: '密码已修改，请重新登录', icon: 'none' })
        auth.clearAuth()
        setTimeout(function () {
          wx.reLaunch({ url: '/pages/login/login' })
        }, 1200)
      })
      .catch(function () {
        that.setData({ saving: false })
      })
  },

  /** 解绑微信（确认后调用接口） */
  onUnbind() {
    if (this.data.unbinding) return
    var that = this
    wx.showModal({
      title: '解绑微信',
      content: '解绑后本微信将无法直接登录，需要重新绑定 ERP 账号。确定解绑吗？',
      confirmColor: '#dc2626',
      success: function (res) {
        if (!res.confirm) return
        that.setData({ unbinding: true })
        request
          .post('/mini/auth/unbind')
          .then(function () {
            that.setData({ unbinding: false })
            wx.showToast({ title: '已解绑微信', icon: 'success' })
          })
          .catch(function () {
            that.setData({ unbinding: false })
          })
      }
    })
  },

  /** 退出登录 */
  onLogout() {
    var that = this
    wx.showModal({
      title: '退出登录',
      content: '确定退出当前账号吗？',
      success: function (res) {
        if (!res.confirm) return
        request
          .post('/mini/auth/logout', {}, { showError: false })
          .catch(function () {})
          .then(function () {
            auth.clearAuth()
            wx.reLaunch({ url: '/pages/login/login' })
          })
      }
    })
  }
})
