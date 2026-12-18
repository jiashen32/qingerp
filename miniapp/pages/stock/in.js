/**
 * 扫码入库页（采购入库并立即审核）：
 * - 扫码/搜索加商品（扫码走 /mini/stocks/barcode/{barcode} 或 LERP-P-{id}；搜索走 /mini/options/products?keyword=）
 * - 已选明细：数量、单价（默认参考进价）
 * - 供应商 picker、仓库 picker（默认仓）、备注
 * - 提交 POST /mini/scan/in → 成功提示单号并清空
 */
var request = require('../../utils/request')
var logic = require('../../utils/logic')
var scan = require('../../utils/scan')

Page({
  data: {
    warehouses: [],
    warehouseIndex: 0,
    suppliers: [],
    supplierIndex: -1,
    items: [],
    totalQtyText: '0.000',
    totalAmountText: '0.00',
    remark: '',
    keyword: '',
    searchResults: [],
    searching: false,
    submitting: false
  },

  onLoad() {
    this.loadOptions()
  },

  /** 加载仓库与供应商选项并选中默认仓库 */
  loadOptions() {
    var that = this
    Promise.all([
      request.get('/mini/options/warehouses'),
      request.get('/mini/options/suppliers')
    ])
      .then(function (res) {
        var warehouses = Array.isArray(res[0]) ? res[0] : []
        var suppliers = Array.isArray(res[1]) ? res[1] : []
        var defIdx = 0
        for (var i = 0; i < warehouses.length; i++) {
          if (warehouses[i].isDefault === 1) {
            defIdx = i
            break
          }
        }
        that.setData({
          warehouses: warehouses,
          warehouseIndex: defIdx,
          suppliers: suppliers
        })
      })
      .catch(function () {
        // 拦截器已提示
      })
  },

  /** 仓库选择变化 */
  onWarehouseChange(e) {
    this.setData({ warehouseIndex: Number(e.detail.value) || 0 })
  },

  /** 供应商选择变化 */
  onSupplierChange(e) {
    this.setData({ supplierIndex: Number(e.detail.value) })
  },

  /** 备注输入 */
  onRemarkInput(e) {
    this.setData({ remark: e.detail.value })
  },

  /** 搜索关键字输入（防抖 300ms 调商品选项接口） */
  onKeywordInput(e) {
    var that = this
    var kw = e.detail.value
    this.setData({ keyword: kw })
    if (this._timer) clearTimeout(this._timer)
    if (!kw || !kw.trim()) {
      this.setData({ searchResults: [], searching: false })
      return
    }
    this.setData({ searching: true })
    this._timer = setTimeout(function () {
      request
        .get('/mini/options/products', { keyword: kw.trim() }, { showError: false })
        .then(function (list) {
          if (that.data.keyword !== kw) return
          that.setData({ searchResults: (list || []).slice(0, 20), searching: false })
        })
        .catch(function () {
          that.setData({ searching: false })
        })
    }, 300)
  },

  /** 扫码加商品 */
  onScanTap() {
    var that = this
    scan
      .scanCode()
      .then(function (res) {
        if (res.type === 'product' && res.productId) {
          that.addByProductId(res.productId)
        } else if (res.barcode) {
          request
            .get('/mini/stocks/barcode/' + encodeURIComponent(res.barcode))
            .then(function (product) {
              if (product && product.id) that.addProduct(product)
            })
            .catch(function () {})
        }
      })
      .catch(function () {})
  },

  /**
   * 按商品 ID 拉取商品信息并加入明细（LERP-P-{id} 扫码）。
   * @param {number} productId 商品 ID
   */
  addByProductId(productId) {
    var that = this
    request
      .get('/mini/options/products', {}, { showError: false })
      .then(function (list) {
        var found = null
        var arr = Array.isArray(list) ? list : []
        for (var i = 0; i < arr.length; i++) {
          if (Number(arr[i].id) === Number(productId)) {
            found = arr[i]
            break
          }
        }
        if (found) {
          that.addProduct(found)
        } else {
          that.addByProductIdFallback(productId)
        }
      })
      .catch(function () {
        that.addByProductIdFallback(productId)
      })
  },

  /** 兜底：从条码接口反查（按 id 搜索）——直接用 /mini/stocks/{productId} 补全商品信息 */
  addByProductIdFallback(productId) {
    var that = this
    request
      .get('/mini/stocks/' + productId, {}, { showError: false })
      .then(function (detail) {
        if (!detail || !detail.productId) return
        that.addProduct({
          id: detail.productId,
          name: detail.productName,
          skuNo: detail.skuNo,
          spec: detail.spec,
          unit: detail.unit,
          purchasePrice: detail.purchasePrice,
          salePrice: detail.salePrice
        })
      })
      .catch(function () {})
  },

  /** 点击搜索结果加商品 */
  onPickProduct(e) {
    var idx = Number(e.currentTarget.dataset.index)
    var product = this.data.searchResults[idx]
    if (product) this.addProduct(product)
    this.setData({ searchResults: [], keyword: '' })
  },

  /**
   * 将商品加入明细：已存在则数量 +1，否则新增一行（单价默认参考进价）。
   * @param {Object} product 商品选项
   */
  addProduct(product) {
    var items = this.data.items.slice()
    var found = -1
    for (var i = 0; i < items.length; i++) {
      if (Number(items[i].productId) === Number(product.id)) {
        found = i
        break
      }
    }
    if (found >= 0) {
      var row = items[found]
      row.qty = Number((Number(row.qty) + 1).toFixed(3))
      items[found] = row
    } else {
      var price = product.purchasePrice === null || product.purchasePrice === undefined ? '' : String(product.purchasePrice)
      items.push({
        productId: product.id,
        productName: product.name || product.productName || '',
        spec: product.spec || '',
        unit: product.unit || '',
        qty: 1,
        qtyText: '1',
        price: price,
        priceText: price,
        amountText: logic.formatMoney(price === '' ? null : price)
      })
    }
    this.refreshItems(items)
  },

  /**
   * 更新明细行数据并重算合计与文本。
   * @param {Array} items 明细行数组
   */
  refreshItems(items) {
    var totalQty = 0
    var totalAmount = 0
    for (var i = 0; i < items.length; i++) {
      var it = items[i]
      var qty = Number(it.qty)
      var price = it.price === '' || it.price === null || it.price === undefined ? null : Number(it.price)
      if (isFinite(qty)) totalQty += qty
      var amount = price === null ? null : Math.round(qty * price * 100) / 100
      it.amountText = logic.formatMoney(amount)
      if (amount !== null) totalAmount += amount
    }
    this.setData({
      items: items,
      totalQtyText: logic.formatQty(totalQty),
      totalAmountText: logic.formatMoney(totalAmount)
    })
  },

  /** 明细数量输入 */
  onQtyInput(e) {
    var idx = Number(e.currentTarget.dataset.index)
    var items = this.data.items.slice()
    items[idx].qty = e.detail.value
    this.refreshItems(items)
  },

  /** 明细单价输入 */
  onPriceInput(e) {
    var idx = Number(e.currentTarget.dataset.index)
    var items = this.data.items.slice()
    items[idx].price = e.detail.value
    this.refreshItems(items)
  },

  /** 删除明细行 */
  onRemoveItem(e) {
    var idx = Number(e.currentTarget.dataset.index)
    var items = this.data.items.slice()
    items.splice(idx, 1)
    this.refreshItems(items)
  },

  /** 提交扫码入库 */
  onSubmit() {
    if (this.data.submitting) return
    var wh = this.data.warehouses[this.data.warehouseIndex]
    if (!wh) {
      request.toast('请选择仓库')
      return
    }
    var supplier = this.data.supplierIndex >= 0 ? this.data.suppliers[this.data.supplierIndex] : null
    if (!supplier) {
      request.toast('请选择供应商')
      return
    }
    var payloadItems = logic.buildItemsPayload(this.data.items)
    if (payloadItems.length === 0) {
      request.toast('请至少添加一个商品并填写数量')
      return
    }
    this.setData({ submitting: true })
    var that = this
    request
      .post('/mini/scan/in', {
        warehouseId: wh.id,
        supplierId: supplier.id,
        items: payloadItems,
        remark: this.data.remark || null
      })
      .then(function (data) {
        that.setData({ submitting: false })
        var orderNo = (data && data.orderNo) || data || ''
        wx.showModal({
          title: '入库成功',
          content: '采购入库单号：' + orderNo,
          showCancel: false,
          success: function () {
            that.setData({ items: [], totalQtyText: '0.000', totalAmountText: '0.00', remark: '' })
          }
        })
      })
      .catch(function () {
        that.setData({ submitting: false })
      })
  }
})
