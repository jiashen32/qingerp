/**
 * 首页（工作台）：
 * - onShow 拉取 /mini/profile 与 /mini/home
 * - 顶部问候（昵称 + 角色名）
 * - 角色入口网格按 perms 显示（buildHomeEntries）
 * - 数据卡片（今日销售、库存预警数、库存总值、今日采购）
 * - 老板/管理员（有 mini:report:view）额外展示 7 日销售趋势小图（mini-chart）
 */
var request = require('../../utils/request')
var auth = require('../../utils/auth')
var logic = require('../../utils/logic')

/** 入口图标（emoji 轻量替代图片资源） */
var ICON_MAP = {
  scanIn: '↓',
  scanOut: '↑',
  saleCreate: '✎',
  check: '✓',
  brief: '📊',
  stock: '📦',
  warning: '⚠',
  orders: '📋'
}

Page({
  data: {
    user: null,
    roleText: '',
    loading: true,
    entries: [],
    cards: [],
    weekTrend: [],
    showTrend: false,
    greeting: '你好'
  },

  onShow() {
    if (!auth.getToken()) {
      wx.reLaunch({ url: '/pages/login/login' })
      return
    }
    this.loadAll()
  },

  onPullDownRefresh() {
    this.loadAll().then(function () {
      wx.stopPullDownRefresh()
    })
  },

  /** 并行加载个人信息与工作台数据 */
  loadAll() {
    var that = this
    return Promise.all([
      request.get('/mini/profile'),
      request.get('/mini/home')
    ])
      .then(function (res) {
        that.applyProfile(res[0])
        that.applyHome(res[1])
        that.setData({ loading: false })
      })
      .catch(function () {
        that.setData({ loading: false })
      })
  },

  /**
   * 应用个人信息：缓存用户/角色/权限并计算角色名与入口。
   * @param {{user?: Object, roleCodes?: string[], roles?: string[], perms?: string[]}} profile 个人信息
   */
  applyProfile(profile) {
    var d = profile || {}
    var roles = d.roleCodes || d.roles || []
    var perms = d.perms || []
    var user = d.user || auth.getUser() || {}
    auth.setUser(user)
    wx.setStorageSync('lighterp_roles', roles)
    wx.setStorageSync('lighterp_perms', perms)
    var roleText = roles.map(function (r) {
      return logic.roleLabel(r)
    }).join(' / ')
    var entries = logic.buildHomeEntries(perms).map(function (e) {
      var out = {}
      for (var k in e) out[k] = e[k]
      out.icon = ICON_MAP[e.key] || '•'
      return out
    })
    var hour = new Date().getHours()
    var greeting = hour < 6 ? '夜深了' : hour < 12 ? '上午好' : hour < 18 ? '下午好' : '晚上好'
    this.setData({
      user: user,
      roleText: roleText,
      entries: entries,
      greeting: greeting,
      showTrend: logic.hasPerm('mini:report:view', roles, perms)
    })
  },

  /**
   * 应用工作台数据：指标卡与 7 日趋势。
   * @param {Object} home /mini/home 返回数据
   */
  applyHome(home) {
    var h = home || {}
    var cards = [
      { key: 'todaySales', label: '今日销售额', value: logic.formatMoney(h.todaySales), tone: 'primary' },
      { key: 'todayPurchase', label: '今日采购额', value: logic.formatMoney(h.todayPurchase), tone: 'default' },
      { key: 'warningCount', label: '库存预警', value: (Number(h.warningCount) || 0) + ' 项', tone: (Number(h.warningCount) || 0) > 0 ? 'danger' : 'success' },
      { key: 'stockValue', label: '库存总值', value: logic.formatMoney(h.stockValue), tone: 'default' }
    ]
    var trend = Array.isArray(h.weekTrend) ? h.weekTrend : []
    this.setData({
      cards: cards,
      weekTrend: logic.buildTrendData(trend)
    })
  },

  /**
   * 点击入口：tab 页用 switchTab，其余 navigateTo。
   * @param {Object} e 事件对象
   */
  onEntryTap(e) {
    var entry = e.currentTarget.dataset.entry
    if (!entry || !entry.path) return
    var path = entry.path
    var qIndex = path.indexOf('?')
    var basePath = qIndex >= 0 ? path.slice(0, qIndex) : path
    if (entry.tab) {
      wx.switchTab({ url: basePath })
      return
    }
    wx.navigateTo({ url: path })
  },

  /** 点击预警卡跳库存页预警模式 */
  onWarningTap(e) {
    var key = e.currentTarget.dataset.key
    if (key === 'warningCount') {
      wx.switchTab({ url: '/pages/stock/index' })
    }
  },

  /** 跳转经营简报 */
  goBrief() {
    wx.navigateTo({ url: '/pages/report/brief' })
  }
})
