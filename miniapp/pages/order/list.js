/**
 * 单据列表页（tabBar 页面）：
 * - 顶部 tabs：采购 / 销售 / 库存（bizGroup = purchase/sales/stock）
 * - 状态筛选 picker（全部/草稿/已生效/已作废）
 * - 分页加载 /mini/orders?bizGroup=&status=&pageNum=&pageSize=
 * - 点击卡片进单据详情
 */
var request = require('../../utils/request')
var auth = require('../../utils/auth')
var logic = require('../../utils/logic')

Page({
  data: {
    tabs: [
      { key: 'purchase', label: '采购' },
      { key: 'sales', label: '销售' },
      { key: 'stock', label: '库存' }
    ],
    activeTab: 'purchase',
    statusOptions: [
      { value: '', label: '全部状态' },
      { value: 0, label: '草稿' },
      { value: 1, label: '已生效' },
      { value: 2, label: '已作废' }
    ],
    statusIndex: 0,
    list: [],
    total: 0,
    pageNum: 1,
    pageSize: 10,
    loading: false,
    finished: false
  },

  onLoad(options) {
    if (options && options.group) {
      var g = String(options.group)
      if (g === 'purchase' || g === 'sales' || g === 'stock') {
        this.setData({ activeTab: g })
      }
    }
  },

  onShow() {
    if (!auth.getToken()) {
      wx.reLaunch({ url: '/pages/login/login' })
      return
    }
    this.reload()
  },

  onPullDownRefresh() {
    this.reload().then(function () {
      wx.stopPullDownRefresh()
    })
  },

  onReachBottom() {
    if (this.data.finished || this.data.loading) return
    this.setData({ pageNum: this.data.pageNum + 1 })
    this.loadList(true)
  },

  /** 重置到第 1 页并加载 */
  reload() {
    this.setData({ pageNum: 1, finished: false, list: [] })
    return this.loadList(false)
  },

  /**
   * 加载单据列表（按分组路由到 /mini/orders?bizGroup=...）。
   * @param {boolean} append 是否追加
   */
  loadList(append) {
    if (this.data.loading) return Promise.resolve()
    this.setData({ loading: true })
    var that = this
    var status = this.data.statusOptions[this.data.statusIndex].value
    var params = logic.buildOrderQuery(this.data.activeTab, status, this.data.pageNum, this.data.pageSize)
    return request
      .get('/mini/orders', params)
      .then(function (data) {
        var rows = (data && data.list) || []
        var total = (data && data.total) || rows.length
        var mapped = rows.map(function (r) {
          var out = {}
          for (var k in r) out[k] = r[k]
          out.bizGroup = that.data.activeTab
          return out
        })
        var list = append ? that.data.list.concat(mapped) : mapped
        that.setData({
          list: list,
          total: total,
          loading: false,
          finished: list.length >= total
        })
      })
      .catch(function () {
        that.setData({ loading: false, finished: true })
      })
  },

  /** 切换分组 tab */
  onTabTap(e) {
    var key = e.currentTarget.dataset.key
    if (!key || key === this.data.activeTab) return
    this.setData({ activeTab: key, statusIndex: 0 })
    this.reload()
  },

  /** 状态筛选变化 */
  onStatusChange(e) {
    this.setData({ statusIndex: Number(e.detail.value) || 0 })
    this.reload()
  },

  /** 点击单据卡片进入详情 */
  onItemTap(e) {
    var item = e.detail.item || {}
    if (!item.id) return
    var group = item.bizGroup || this.data.activeTab
    wx.navigateTo({ url: '/pages/order/detail?group=' + group + '&id=' + item.id })
  }
})
