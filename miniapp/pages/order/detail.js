/**
 * 单据详情页：
 * - 路由参数：group（purchase/sales/stock）+ id
 * - 加载 /mini/orders/{group}/{id}：单头、明细、状态标签
 * - 已生效（status=1）且有 mini:order:void 权限：显示作废按钮，确认后 POST /mini/orders/{group}/{id}/void 并刷新
 */
var request = require('../../utils/request')
var auth = require('../../utils/auth')
var logic = require('../../utils/logic')

/** 分组类型中文名 */
var GROUP_LABEL = { purchase: '采购', sales: '销售', stock: '库存' }

Page({
  data: {
    group: 'purchase',
    id: null,
    detail: null,
    items: [],
    loading: true,
    voiding: false,
    canVoid: false,
    groupLabel: '采购'
  },

  onLoad(options) {
    var group = (options && options.group) || 'purchase'
    var id = options && options.id ? Number(options.id) : null
    this.setData({
      group: group,
      id: id,
      groupLabel: GROUP_LABEL[group] || '单据'
    })
  },

  onShow() {
    if (this.data.id) this.loadDetail()
    else this.setData({ loading: false })
  },

  onPullDownRefresh() {
    this.loadDetail().then(function () {
      wx.stopPullDownRefresh()
    })
  },

  /** 加载单据详情 */
  loadDetail() {
    var that = this
    this.setData({ loading: true })
    return request
      .get('/mini/orders/' + this.data.group + '/' + this.data.id)
      .then(function (detail) {
        var d = detail || {}
        var items = (d.items || []).map(function (it) {
          return {
            id: it.id,
            productId: it.productId,
            productName: it.productName || '',
            skuNo: it.skuNo || '',
            spec: it.spec || '',
            unit: it.unit || '',
            qtyText: logic.formatQty(it.qty),
            priceText: logic.formatPrice(it.price !== undefined ? it.price : it.costPrice),
            amountText: logic.formatMoney(it.amount),
            remark: it.remark || ''
          }
        })
        that.setData({
          detail: d,
          items: items,
          loading: false,
          canVoid: Number(d.status) === 1 && auth.hasPerm('mini:order:void')
        })
      })
      .catch(function () {
        that.setData({ loading: false })
      })
  },

  /** 作废单据（二次确认后调用接口并刷新） */
  onVoid() {
    if (this.data.voiding) return
    var that = this
    var no = (this.data.detail && (this.data.detail.orderNo || this.data.detail.returnNo || this.data.detail.adjustNo || this.data.detail.checkNo || this.data.detail.transferNo)) || ''
    wx.showModal({
      title: '作废确认',
      content: '确定作废单据「' + no + '」吗？作废后库存与金额将回退。',
      confirmColor: '#dc2626',
      success: function (res) {
        if (!res.confirm) return
        that.setData({ voiding: true })
        request
          .post('/mini/orders/' + that.data.group + '/' + that.data.id + '/void')
          .then(function () {
            that.setData({ voiding: false })
            wx.showToast({ title: '作废成功', icon: 'success' })
            that.loadDetail()
          })
          .catch(function () {
            that.setData({ voiding: false })
          })
      }
    })
  },

  /** 返回 */
  goBack() {
    wx.navigateBack()
  }
})
