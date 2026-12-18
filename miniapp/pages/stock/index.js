/**
 * 库存查询页（tabBar 页面）：
 * - 搜索框关键字、仓库 picker、预警开关（缺货/积压/全部）
 * - 分页加载 /mini/stocks?keyword=&warehouseId=&warnType=
 * - 扫码按钮：扫条码后查询 /mini/stocks/barcode/{barcode} 定位商品并跳详情
 * - 点击商品卡片进入商品库存详情
 * - 从首页「库存预警」入口进入时 route 参数 warn=1，默认只显示预警商品
 */
var request = require('../../utils/request')
var auth = require('../../utils/auth')
var logic = require('../../utils/logic')
var scan = require('../../utils/scan')

var PAGE_SIZE = 10

Page({
  data: {
    keyword: '',
    warehouses: [],
    warehouseIndex: 0,
    warehouseId: null,
    warnMode: false,
    warnType: '',
    list: [],
    total: 0,
    pageNum: 1,
    loading: false,
    loadMore: false,
    finished: false
  },

  onLoad(options) {
    if (options && options.warn === '1') {
      this.setData({ warnMode: true, warnType: 'low' })
    }
    this.loadWarehouses()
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

  /** 加载仓库下拉选项 */
  loadWarehouses() {
    var that = this
    request
      .get('/mini/options/warehouses', {}, { showError: false })
      .then(function (list) {
        var arr = Array.isArray(list) ? list : []
        var opts = [{ id: null, name: '全部仓库' }].concat(arr)
        that.setData({ warehouses: opts })
      })
      .catch(function () {
        that.setData({ warehouses: [{ id: null, name: '全部仓库' }] })
      })
  },

  /** 重置到第 1 页并加载 */
  reload() {
    this.setData({ pageNum: 1, finished: false, list: [] })
    return this.loadList(false)
  },

  /**
   * 加载库存列表。
   * @param {boolean} append 是否追加（触底加载）
   */
  loadList(append) {
    if (this.data.loading) return Promise.resolve()
    this.setData({ loading: true })
    var that = this
    var params = { pageNum: this.data.pageNum, pageSize: PAGE_SIZE }
    if (this.data.keyword) params.keyword = this.data.keyword
    if (this.data.warehouseId) params.warehouseId = this.data.warehouseId
    if (this.data.warnType) params.warnType = this.data.warnType
    return request
      .get('/mini/stocks', params)
      .then(function (data) {
        var rows = (data && data.list) || []
        var list = append ? that.data.list.concat(rows) : rows
        var total = (data && data.total) || 0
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

  /** 关键字输入 */
  onKeywordInput(e) {
    this.setData({ keyword: e.detail.value })
  },

  /** 点击搜索 */
  onSearch() {
    this.reload()
  },

  /** 仓库选择变化 */
  onWarehouseChange(e) {
    var idx = Number(e.detail.value) || 0
    var wh = this.data.warehouses[idx]
    this.setData({ warehouseIndex: idx, warehouseId: wh ? wh.id : null })
    this.reload()
  },

  /** 切换预警模式 */
  onToggleWarn() {
    var next = !this.data.warnMode
    this.setData({ warnMode: next, warnType: next ? 'low' : '' })
    this.reload()
  },

  /** 扫码查商品：按条码调 /mini/stocks/barcode/{barcode} 定位并跳详情 */
  onScanTap() {
    var that = this
    scan
      .scanCode()
      .then(function (res) {
        if (res.type === 'product' && res.productId) {
          wx.navigateTo({ url: '/pages/stock/detail?productId=' + res.productId })
          return
        }
        if (res.barcode) {
          that.locateByBarcode(res.barcode)
        }
      })
      .catch(function () {
        // 用户取消扫码
      })
  },

  /**
   * 按条码定位商品库存。
   * @param {string} barcode 条码
   */
  locateByBarcode(barcode) {
    request
      .get('/mini/stocks/barcode/' + encodeURIComponent(barcode))
      .then(function (product) {
        if (product && product.id) {
          wx.navigateTo({ url: '/pages/stock/detail?productId=' + product.id })
        } else {
          request.toast('未找到该条码对应的商品')
        }
      })
      .catch(function () {
        // 拦截器已提示
      })
  },

  /** 点击商品卡片进入详情 */
  onItemTap(e) {
    var item = e.detail.item || {}
    if (item.productId) {
      wx.navigateTo({ url: '/pages/stock/detail?productId=' + item.productId })
    }
  },

  /** 去扫码入库 */
  goStockIn() {
    wx.navigateTo({ url: '/pages/stock/in' })
  },

  /** 去扫码出库 */
  goStockOut() {
    wx.navigateTo({ url: '/pages/stock/out' })
  }
})
