/**
 * 商品库存详情页：各仓库存卡片 + 最近 10 条流水。
 * 路由参数：productId
 */
var request = require('../../utils/request')
var logic = require('../../utils/logic')

Page({
  data: {
    productId: null,
    detail: null,
    loading: true,
    totalQtyText: '—',
    totalValueText: '—',
    purchasePriceText: '—',
    salePriceText: '—',
    stocks: [],
    flows: []
  },

  onLoad(options) {
    var productId = options && options.productId ? Number(options.productId) : null
    this.setData({ productId: productId })
    if (productId) {
      this.loadDetail()
    } else {
      this.setData({ loading: false })
    }
  },

  onPullDownRefresh() {
    this.loadDetail().then(function () {
      wx.stopPullDownRefresh()
    })
  },

  /** 加载商品各仓库存与最近流水 */
  loadDetail() {
    var that = this
    this.setData({ loading: true })
    return request
      .get('/mini/stocks/' + this.data.productId)
      .then(function (detail) {
        var d = detail || {}
        var stocks = (d.stocks || []).map(function (s) {
          return {
            warehouseId: s.warehouseId,
            warehouseName: s.warehouseName,
            quantityText: logic.formatQty(s.quantity),
            avgCostText: logic.formatPrice(s.avgCost),
            stockValueText: logic.formatMoney(s.stockValue),
            warnType: s.warnType || 'normal'
          }
        })
        var flows = (d.flows || []).map(function (f) {
          return {
            id: f.id,
            bizTypeName: f.bizTypeName,
            direction: f.direction,
            qtyText: (f.direction === 1 ? '+' : '-') + logic.formatQty(f.quantity),
            afterQtyText: logic.formatQty(f.afterQty),
            bizNo: f.bizNo,
            bizDate: logic.formatDate(f.operTime || f.bizDate, true)
          }
        })
        that.setData({
          detail: d,
          stocks: stocks,
          flows: flows,
          totalQtyText: logic.formatQty(d.totalQty),
          totalValueText: logic.formatMoney(d.totalValue),
          purchasePriceText: logic.formatPrice(d.purchasePrice),
          salePriceText: logic.formatPrice(d.salePrice),
          loading: false
        })
      })
      .catch(function () {
        that.setData({ loading: false })
      })
  },

  /** 返回上一页 */
  goBack() {
    wx.navigateBack()
  }
})
