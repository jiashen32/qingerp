/**
 * 盘点单详情页：
 * - 加载 /mini/checks/{id}：明细列表（商品、账面、实盘输入、差异）
 * - 草稿状态可录入实盘数并保存 PUT /mini/checks/{id}/items {items:[{id, actualQty}]}
 * - 提交审核 POST /mini/checks/{id}/audit → 刷新为只读
 */
var request = require('../../utils/request')
var logic = require('../../utils/logic')

Page({
  data: {
    id: null,
    detail: null,
    items: [],
    loading: true,
    saving: false,
    auditing: false,
    diffSummary: '0 盈 / 0 亏'
  },

  onLoad(options) {
    var id = options && options.id ? Number(options.id) : null
    this.setData({ id: id })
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

  /** 加载盘点单详情并计算每行差异 */
  loadDetail() {
    var that = this
    this.setData({ loading: true })
    return request
      .get('/mini/checks/' + this.data.id)
      .then(function (detail) {
        var d = detail || {}
        var items = (d.items || []).map(function (it) {
          var diff = logic.calcDiff(it.actualQty, it.bookQty)
          return {
            id: it.id,
            productId: it.productId,
            productName: it.productName,
            skuNo: it.skuNo,
            spec: it.spec,
            unit: it.unit,
            bookQty: it.bookQty,
            actualQty: it.actualQty === null || it.actualQty === undefined ? '' : String(it.actualQty),
            diff: diff,
            diffText: diff === null ? '—' : (diff > 0 ? '+' : '') + logic.formatQty(diff),
            diffClass: diff === null ? '' : diff > 0 ? 'text-success' : diff < 0 ? 'text-danger' : 'muted',
            diffTag: diff === null ? '未盘' : diff > 0 ? '盘盈' : diff < 0 ? '盘亏' : '一致',
            diffTagClass: diff === null ? 'tag-info' : diff > 0 ? 'tag-success' : diff < 0 ? 'tag-danger' : 'tag-info'
          }
        })
        that.setData({
          detail: d,
          items: items,
          loading: false
        })
        that.updateSummary(items)
      })
      .catch(function () {
        that.setData({ loading: false })
      })
  },

  /**
   * 根据明细计算盘盈/盘亏计数。
   * @param {Array} items 明细行
   */
  updateSummary(items) {
    var gain = 0
    var loss = 0
    for (var i = 0; i < items.length; i++) {
      var d = items[i].diff
      if (d === null) continue
      if (d > 0) gain++
      else if (d < 0) loss++
    }
    this.setData({ diffSummary: gain + ' 盈 / ' + loss + ' 亏' })
  },

  /** 实盘数量输入 */
  onActualInput(e) {
    var idx = Number(e.currentTarget.dataset.index)
    var items = this.data.items.slice()
    var row = items[idx]
    var val = e.detail.value
    row.actualQty = val
    var diff = logic.calcDiff(val, row.bookQty)
    row.diff = diff
    row.diffText = diff === null ? '—' : (diff > 0 ? '+' : '') + logic.formatQty(diff)
    row.diffClass = diff === null ? '' : diff > 0 ? 'text-success' : diff < 0 ? 'text-danger' : 'muted'
    row.diffTag = diff === null ? '未盘' : diff > 0 ? '盘盈' : diff < 0 ? '盘亏' : '一致'
    row.diffTagClass = diff === null ? 'tag-info' : diff > 0 ? 'tag-success' : diff < 0 ? 'tag-danger' : 'tag-info'
    items[idx] = row
    this.setData({ items: items })
    this.updateSummary(items)
  },

  /** 保存实盘数量 */
  onSave() {
    if (this.data.saving) return
    var payload = []
    for (var i = 0; i < this.data.items.length; i++) {
      var it = this.data.items[i]
      var actual = it.actualQty === '' || it.actualQty === null || it.actualQty === undefined ? null : Number(it.actualQty)
      payload.push({ id: it.id, actualQty: isFinite(actual) ? actual : null })
    }
    this.setData({ saving: true })
    var that = this
    request
      .put('/mini/checks/' + this.data.id + '/items', { items: payload })
      .then(function () {
        that.setData({ saving: false })
        wx.showToast({ title: '实盘数量已保存', icon: 'success' })
        that.loadDetail()
      })
      .catch(function () {
        that.setData({ saving: false })
      })
  },

  /** 提交审核（二次确认） */
  onAudit() {
    if (this.data.auditing) return
    var that = this
    wx.showModal({
      title: '审核确认',
      content: '确定提交审核该盘点单吗？审核后将按实时库存计算差异并调整库存。',
      success: function (res) {
        if (!res.confirm) return
        that.setData({ auditing: true })
        request
          .post('/mini/checks/' + that.data.id + '/audit')
          .then(function () {
            that.setData({ auditing: false })
            wx.showToast({ title: '审核成功', icon: 'success' })
            that.loadDetail()
          })
          .catch(function () {
            that.setData({ auditing: false })
          })
      }
    })
  },

  /** 返回 */
  goBack() {
    wx.navigateBack()
  }
})
