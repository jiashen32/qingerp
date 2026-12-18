/**
 * 盘点单列表页（tab: 首页「库存盘点」入口）：
 * - 仓库 picker + 状态筛选（全部/草稿/已审核）
 * - 列表：单号、仓库、日期、状态、明细数；点击进详情
 * - 新建按钮：POST /mini/checks {warehouseId} → 跳详情
 */
var request = require('../../utils/request')
var logic = require('../../utils/logic')

Page({
  data: {
    warehouses: [],
    warehouseIndex: 0,
    warehouseId: null,
    statusOptions: [
      { value: '', label: '全部状态' },
      { value: 0, label: '草稿' },
      { value: 1, label: '已审核' }
    ],
    statusIndex: 0,
    list: [],
    total: 0,
    pageNum: 1,
    loading: false,
    creating: false,
    finished: false
  },

  onLoad() {
    this.loadWarehouses()
  },

  onShow() {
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

  /** 加载仓库选项 */
  loadWarehouses() {
    var that = this
    request
      .get('/mini/options/warehouses', {}, { showError: false })
      .then(function (list) {
        var arr = Array.isArray(list) ? list : []
        that.setData({ warehouses: arr })
        if (arr.length > 0) {
          that.setData({ warehouseId: arr[that.data.warehouseIndex].id })
        }
      })
      .catch(function () {})
  },

  /** 重置并加载 */
  reload() {
    this.setData({ pageNum: 1, finished: false })
    return this.loadList(false)
  },

  /**
   * 加载盘点单列表。
   * @param {boolean} append 是否追加
   */
  loadList(append) {
    if (this.data.loading) return Promise.resolve()
    this.setData({ loading: true })
    var that = this
    var params = { pageNum: this.data.pageNum, pageSize: 10 }
    if (this.data.warehouseId) params.warehouseId = this.data.warehouseId
    var status = this.data.statusOptions[this.data.statusIndex].value
    if (status !== '') params.status = status
    return request
      .get('/mini/checks', params)
      .then(function (data) {
        var rows = (data && data.list) || []
        var list = append ? that.data.list.concat(rows) : rows
        var total = (data && data.total) || rows.length
        for (var i = 0; i < list.length; i++) {
          list[i].checkDateText = logic.formatDate(list[i].checkDate, true)
          list[i].statusText = list[i].status === 1 ? '已审核' : list[i].status === 2 ? '已作废' : '草稿'
        }
        that.setData({ list: list, total: total, loading: false, finished: list.length >= total })
      })
      .catch(function () {
        that.setData({ loading: false, finished: true })
      })
  },

  /** 仓库选择变化 */
  onWarehouseChange(e) {
    var idx = Number(e.detail.value) || 0
    var wh = this.data.warehouses[idx]
    this.setData({ warehouseIndex: idx, warehouseId: wh ? wh.id : null })
    this.reload()
  },

  /** 状态选择变化 */
  onStatusChange(e) {
    this.setData({ statusIndex: Number(e.detail.value) || 0 })
    this.reload()
  },

  /** 新建盘点单（按当前所选仓库）→ 跳详情 */
  onCreate() {
    if (this.data.creating) return
    var wh = this.data.warehouses[this.data.warehouseIndex]
    if (!wh) {
      request.toast('请先选择仓库')
      return
    }
    this.setData({ creating: true })
    var that = this
    request
      .post('/mini/checks', { warehouseId: wh.id })
      .then(function (id) {
        that.setData({ creating: false })
        if (id && typeof id === 'object' && id.id) id = id.id
        wx.showToast({ title: '已创建盘点单', icon: 'success', duration: 800 })
        wx.navigateTo({ url: '/pages/check/detail?id=' + id })
      })
      .catch(function () {
        that.setData({ creating: false })
      })
  },

  /** 点击盘点单进入详情 */
  onItemTap(e) {
    var id = e.currentTarget.dataset.id
    if (id) wx.navigateTo({ url: '/pages/check/detail?id=' + id })
  }
})
